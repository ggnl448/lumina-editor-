package ru.lumina.photoeditor.ui

import androidx.compose.ui.graphics.ImageBitmap
import ru.lumina.photoeditor.ai.AiModelId
import ru.lumina.photoeditor.model.EditorDocument

enum class EditorTab(val title: String, val subtitle: String) {
    ADJUST("Правка", "Свет, цвет и эффекты"),
    PRESETS("Фильтры", "Готовые цветовые стили"),
    BACKGROUND("Фон", "ИИ-вырезание и замена фона"),
    GEOMETRY("Кадр", "Поворот, отражение и кадрирование"),
}

/** Последний отрисованный кадр предпросмотра. */
data class PreviewFrame(
    val document: EditorDocument,
    val bitmap: ImageBitmap,
)

data class AiBusyState(
    val model: AiModelId,
    val stage: String,
)

data class ErrorInfo(
    val title: String,
    val message: String,
    val hint: String? = null,
)
