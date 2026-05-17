package com.keqing.sillytavernmobile.data

import kotlinx.serialization.Serializable

@Serializable
data class Character(
    val id: String,
    val name: String,
    val description: String = "",
    val personality: String = "",
    val scenario: String = "",
    val firstMes: String = "",
    val avatarPath: String? = null
)

@Serializable
data class Message(
    val role: String, // "user", "assistant", "system"
    val content: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Serializable
data class ApiSettings(
    val baseUrl: String = "https://api.openai.com/v1/",
    val apiKey: String = "",
    val model: String = "gpt-3.5-turbo",
    val temperature: Float = 0.7f,
    val useHttps: Boolean = true,
    val port: String = ""
)
