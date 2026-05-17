package com.keqing.sillytavernmobile.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.keqing.sillytavernmobile.network.ChatCompletionMessage
import com.keqing.sillytavernmobile.network.ChatCompletionRequest
import com.keqing.sillytavernmobile.network.OpenAiService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

private val Context.dataStore by preferencesDataStore(name = "settings")

class ChatRepository(private val context: Context) {

    private val SETTINGS_KEY = stringPreferencesKey("api_settings")

    val apiSettings: Flow<ApiSettings> = context.dataStore.data.map { preferences ->
        val json = preferences[SETTINGS_KEY] ?: return@map ApiSettings()
        try {
            Json.decodeFromString<ApiSettings>(json)
        } catch (e: Exception) {
            ApiSettings()
        }
    }

    suspend fun saveSettings(settings: ApiSettings) {
        context.dataStore.edit { preferences ->
            preferences[SETTINGS_KEY] = Json.encodeToString(settings)
        }
    }

    private fun createService(settings: ApiSettings): OpenAiService {
        val interceptor = HttpLoggingInterceptor().apply {
            // 注意：Level.BODY 会导致 OkHttp 等待整个响应下载完才打印日志，从而破坏流式传输。
            // 调试流式传输时必须使用 Level.HEADERS 或 Level.BASIC。
            level = HttpLoggingInterceptor.Level.HEADERS
        }
        val client = OkHttpClient.Builder()
            .addInterceptor(interceptor)
            .connectTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
            .readTimeout(60, java.util.concurrent.TimeUnit.SECONDS)
            .build()

        // 修复 URL 拼接逻辑：确保端口紧跟在域名后面
        val rawUrl = settings.baseUrl.removePrefix("http://").removePrefix("https://").trimEnd('/')
        val scheme = if (settings.useHttps) "https" else "http"
        
        val baseUrl = if (settings.port.isNotEmpty()) {
            // 如果有端口，找到第一个 '/' 并插入端口
            if (rawUrl.contains("/")) {
                val host = rawUrl.substringBefore("/")
                val path = rawUrl.substringAfter("/")
                "$scheme://$host:${settings.port}/$path/"
            } else {
                "$scheme://$rawUrl:${settings.port}/"
            }
        } else {
            "$scheme://$rawUrl/"
        }

        return Retrofit.Builder()
            .baseUrl(baseUrl.replace("//", "/").replace(":/", "://"))
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(OpenAiService::class.java)
    }

    fun sendMessageStream(
        settings: ApiSettings,
        history: List<Message>,
        character: Character?
    ): Flow<String> = flow {
        val service = createService(settings)
        
        val systemPrompt = character?.let {
            """
            Roleplay as ${it.name}. 
            Description: ${it.description}
            Personality: ${it.personality}
            Scenario: ${it.scenario}
            """.trimIndent()
        } ?: "You are a helpful AI assistant."

        val messages = mutableListOf<ChatCompletionMessage>()
        messages.add(ChatCompletionMessage("system", systemPrompt))
        messages.addAll(history.map { ChatCompletionMessage(it.role, it.content) })

        val request = ChatCompletionRequest(
            model = settings.model.ifBlank { "gpt-3.5-turbo" },
            temperature = settings.temperature,
            messages = messages,
            stream = true
        )

        val responseBody = service.getChatCompletionStream("Bearer ${settings.apiKey}", request)
        val reader = responseBody.byteStream().bufferedReader()

        try {
            while (true) {
                val line = reader.readLine() ?: break
                if (line.startsWith("data: ")) {
                    val data = line.substring(6).trim()
                    if (data == "[DONE]") break
                    
                    try {
                        val chunk = Json { ignoreUnknownKeys = true }.decodeFromString<com.keqing.sillytavernmobile.network.ChatCompletionChunk>(data)
                        chunk.choices.firstOrNull()?.delta?.content?.let { content ->
                            emit(content)
                        }
                    } catch (e: Exception) {
                        // Ignore malformed JSON
                    }
                }
            }
        } finally {
            reader.close()
        }
    }.flowOn(Dispatchers.IO)
}
