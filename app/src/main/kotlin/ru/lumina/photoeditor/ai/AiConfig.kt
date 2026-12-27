package ru.lumina.photoeditor.ai

/** Общие настройки связи Android-приложения и опционального локального сервиса Lumina AI. */
object AiConfig {
    const val HOST = "127.0.0.1"
    const val DEFAULT_PORT = 3927
    const val SERVICE_NAME = "lumina-ai"
    val baseUrl: String get() = "http://$HOST:$DEFAULT_PORT"
}

enum class AiModelId(
    val apiId: String,
    val displayName: String,
    val tagline: String,
    val description: String,
    val downloadHint: String,
) {
    RMBG(
        apiId = "rmbg",
        displayName = "RMBG-1.4",
        tagline = "Универсальная",
        description = "Предметы, сцены, животные и люди. Лучший выбор для сложных фотографий.",
        downloadHint = "Сервер / локально",
    ),
    MODNET(
        apiId = "modnet",
        displayName = "MODNet",
        tagline = "Портреты",
        description = "Компактный режим для портретов и селфи с мягкими краями.",
        downloadHint = "Сервер / локально",
    ),
}
