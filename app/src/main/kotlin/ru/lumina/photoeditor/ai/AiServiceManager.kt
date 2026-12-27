package ru.lumina.photoeditor.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

class AiServiceException(message: String, cause: Throwable? = null) : Exception(message, cause)

/**
 * Проверяет доступность локального TypeScript-сервиса Lumina AI (если он запущен
 * на хосте и проброшен на 127.0.0.1:3927). На Android запуск Node.js не поддерживается,
 * поэтому при недоступности сервиса возвращается null и используется встроенное
 * локальное удаление фона на устройстве.
 */
class AiServiceManager(
    private val port: Int = AiConfig.DEFAULT_PORT,
) {
    private val baseUrl = "http://${AiConfig.HOST}:$port"

    suspend fun findRunningServiceUrl(): String? = withContext(Dispatchers.IO) {
        if (isHealthy()) baseUrl else null
    }

    fun close() {
        // Android не запускает дочерний Node.js-процесс.
    }

    private fun isHealthy(): Boolean {
        var connection: HttpURLConnection? = null
        return try {
            connection = (URL("$baseUrl/health").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 600
                readTimeout = 800
                setRequestProperty("Accept", "application/json")
            }
            if (connection.responseCode != HttpURLConnection.HTTP_OK) return false
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)
            json.optString("status") == "ok" && json.optString("service") == AiConfig.SERVICE_NAME
        } catch (_: Exception) {
            false
        } finally {
            connection?.disconnect()
        }
    }
}
