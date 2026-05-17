package com.keqing.sillytavernmobile.data

import android.content.Context
import android.net.Uri
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.InputStream
import java.nio.charset.Charset
import java.util.Base64

@Serializable
data class SillyTavernCharacter(
    val name: String = "",
    val description: String = "",
    val personality: String = "",
    val scenario: String = "",
    val first_mes: String = "",
    val mes_example: String = ""
)

object CharacterParser {
    private val json = Json { ignoreUnknownKeys = true }

    fun parseFromUri(context: Context, uri: Uri): Character? {
        return try {
            context.contentResolver.openInputStream(uri)?.use { inputStream ->
                // 1. 尝试读取 PNG tEXt chunk (SillyTavern 标准)
                val stData = readCharaChunk(inputStream)
                if (stData != null) {
                    val decoded = String(Base64.getDecoder().decode(stData))
                    val stChar = json.decodeFromString<SillyTavernCharacter>(decoded)
                    return Character(
                        id = System.currentTimeMillis().toString(),
                        name = stChar.name,
                        description = stChar.description,
                        personality = stChar.personality,
                        scenario = stChar.scenario,
                        firstMes = stChar.first_mes
                    )
                }
                null
            }
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    private fun readCharaChunk(inputStream: InputStream): String? {
        val bytes = inputStream.readBytes()
        val pngHeader = byteArrayOf(0x89.toByte(), 'P'.code.toByte(), 'N'.code.toByte(), 'G'.code.toByte(), 0x0D.toByte(), 0x0A.toByte(), 0x1A.toByte(), 0x0A.toByte())
        
        if (!bytes.take(8).toByteArray().contentEquals(pngHeader)) return null

        var offset = 8
        while (offset < bytes.size) {
            val length = readInt(bytes, offset)
            val type = String(bytes.sliceArray(offset + 4 until offset + 8))
            
            if (type == "tEXt") {
                val data = bytes.sliceArray(offset + 8 until offset + 8 + length)
                val text = String(data, Charset.forName("ISO-8859-1"))
                if (text.startsWith("chara\u0000")) {
                    return text.substringAfter("chara\u0000")
                }
            }
            offset += length + 12
        }
        return null
    }

    private fun readInt(bytes: ByteArray, offset: Int): Int {
        return ((bytes[offset].toInt() and 0xFF) shl 24) or
               ((bytes[offset + 1].toInt() and 0xFF) shl 16) or
               ((bytes[offset + 2].toInt() and 0xFF) shl 8) or
               (bytes[offset + 3].toInt() and 0xFF)
    }
}
