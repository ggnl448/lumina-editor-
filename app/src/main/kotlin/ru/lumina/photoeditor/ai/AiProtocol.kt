package ru.lumina.photoeditor.ai

data class HealthResponse(
    val status: String = "",
    val service: String = "",
    val version: String = "",
    val defaultModel: String = "",
    val loadedModel: String? = null,
)

data class RemoveBackgroundRequest(
    val imageBase64: String,
    val mimeType: String = "image/png",
    val model: String,
    val output: String = "mask",
)

data class RemoveBackgroundResponse(
    val imageBase64: String,
    val output: String = "mask",
    val width: Int = 0,
    val height: Int = 0,
    val model: String = "",
    val modelName: String = "",
    val durationMs: Long = 0,
    val loadDurationMs: Long = 0,
)

data class ApiErrorResponse(
    val error: String = "",
    val message: String = "",
)
