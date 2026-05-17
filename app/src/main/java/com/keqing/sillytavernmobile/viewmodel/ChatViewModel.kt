package com.keqing.sillytavernmobile.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.keqing.sillytavernmobile.data.ApiSettings
import com.keqing.sillytavernmobile.data.ChatRepository
import com.keqing.sillytavernmobile.data.Message
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class ChatViewModel(private val repository: ChatRepository) : ViewModel() {

    private val _messages = MutableStateFlow<List<Message>>(emptyList())
    val messages: StateFlow<List<Message>> = _messages.asStateFlow()

    private val _settings = MutableStateFlow(ApiSettings())
    val settings: StateFlow<ApiSettings> = _settings.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _currentCharacter = MutableStateFlow<com.keqing.sillytavernmobile.data.Character?>(null)
    val currentCharacter: StateFlow<com.keqing.sillytavernmobile.data.Character?> = _currentCharacter.asStateFlow()

    init {
        viewModelScope.launch {
            repository.apiSettings.collect {
                _settings.value = it
            }
        }
    }

    fun importCharacter(context: android.content.Context, uri: android.net.Uri) {
        viewModelScope.launch {
            val character = com.keqing.sillytavernmobile.data.CharacterParser.parseFromUri(context, uri)
            if (character != null) {
                _currentCharacter.value = character
                // 导入后可以自动发送开场白
                if (character.firstMes.isNotBlank()) {
                    _messages.value = listOf(Message("assistant", character.firstMes))
                }
            } else {
                _messages.value = _messages.value + Message("system", "Error: Failed to parse character card. Make sure it's a valid SillyTavern card.")
            }
        }
    }

    fun updateSettings(newSettings: ApiSettings) {
        viewModelScope.launch {
            repository.saveSettings(newSettings)
        }
    }

    fun sendMessage(text: String) {
        if (text.isBlank()) return
        
        val userMessage = Message("user", text)
        _messages.value = _messages.value + userMessage
        
        viewModelScope.launch {
            _isLoading.value = true
            val assistantMessage = Message("assistant", "")
            _messages.value = _messages.value + assistantMessage
            val assistantMessageIndex = _messages.value.size - 1

            try {
                repository.sendMessageStream(_settings.value, _messages.value.dropLast(1), _currentCharacter.value)
                    .collect { chunk ->
                        val updatedMessages = _messages.value.toMutableList()
                        val currentContent = updatedMessages[assistantMessageIndex].content
                        updatedMessages[assistantMessageIndex] = updatedMessages[assistantMessageIndex].copy(
                            content = currentContent + chunk
                        )
                        _messages.value = updatedMessages
                    }
            } catch (e: Exception) {
                _messages.value = _messages.value + Message("system", "Error: ${e.message}")
            } finally {
                _isLoading.value = false
            }
        }
    }
    
    fun clearChat() {
        _messages.value = emptyList()
    }
}
