package ru.lumina.photoeditor.ai

import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** HTTP-клиент к локальному TypeScript-сервису ИИ через HttpURLConnection. */
class BackgroundRemovalClient {

    suspend fun removeBackgroundMask(
        serviceUrl: String,
        imagePng: ByteArray,
        model: AiModelId,
    ): RemoveBackgroundResponse = withContext(Dispatchers.IO) {
        val requestJson = JSONObject().apply {
            put("imageBase64", Base64.encodeToString(imagePng, Base64.NO_WRAP))
            put("mimeType", "image/png")
            put("model", model.apiId)
            put("output", "mask")
        }.toString()

        var connection: HttpURLConnection? = null
        try {
            connection = (URL("$serviceUrl/api/v1/remove-background").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 5000
                readTimeout = 180_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                setRequestProperty("Accept", "application/json")
            }

            connection.outputStream.bufferedWriter(Charsets.UTF_8).use { writer ->
                writer.write(requestJson)
            }

            val code = connection.responseCode
            val body = (if (code in 200..299) connection.inputStream else connection.errorStream)
                ?.bufferedReader(Charsets.UTF_8)
                ?.use { it.readText() }
                .orEmpty()

            if (code !in 200..299) {
                val message = runCatching {
                    JSONObject(body).optString("message")
                }.getOrNull()?.takeIf { it.isNotBlank() }
                    ?: "ИИ-сервис вернул ошибку HTTP $code."
                throw AiServiceException(message)
            }

            val json = JSONObject(body)
            RemoveBackgroundResponse(
                imageBase64 = json.optString("imageBase64"),
                output = json.optString("output", "mask"),
                width = json.optInt("width", 0),
                height = json.optInt("height", 0),
                model = json.optString("model", model.apiId),
                modelName = json.optString("modelName", model.displayName),
                durationMs = json.optLong("durationMs", 0L),
                loadDurationMs = json.optLong("loadDurationMs", 0L),
            )
        } catch (e: AiServiceException) {
            throw e
        } catch (e: IOException) {
            throw AiServiceException("Не удалось связаться с ИИ-сервисом по адресу $serviceUrl.", e)
        } catch (e: Exception) {
            throw AiServiceException("Некорректный ответ ИИ-сервиса: ${e.message}", e)
        } finally {
            connection?.disconnect()
        }
    }
}
