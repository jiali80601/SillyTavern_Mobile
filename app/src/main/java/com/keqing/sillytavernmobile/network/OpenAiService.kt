package com.keqing.sillytavernmobile.network

import com.keqing.sillytavernmobile.data.Message
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Streaming
import kotlinx.serialization.Serializable
import okhttp3.ResponseBody

@Serializable
data class ChatCompletionRequest(
    val model: String,
    val messages: List<ChatCompletionMessage>,
    val temperature: Float,
    val stream: Boolean = false
)

@Serializable
data class ChatCompletionMessage(
    val role: String,
    val content: String
)

@Serializable
data class ChatCompletionResponse(
    val choices: List<Choice>
)

@Serializable
data class Choice(
    val message: ChatCompletionMessage
)

@Serializable
data class ChatCompletionChunk(
    val choices: List<ChunkChoice>
)

@Serializable
data class ChunkChoice(
    val delta: ChunkDelta
)

@Serializable
data class ChunkDelta(
    val content: String? = null
)

interface OpenAiService {
    @POST("chat/completions")
    suspend fun getChatCompletion(
        @Header("Authorization") apiKey: String,
        @Body request: ChatCompletionRequest
    ): ChatCompletionResponse

    @Streaming
    @POST("chat/completions")
    suspend fun getChatCompletionStream(
        @Header("Authorization") apiKey: String,
        @Body request: ChatCompletionRequest
    ): ResponseBody
}
