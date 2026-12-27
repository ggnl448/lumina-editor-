package ru.lumina.photoeditor.ui

import ru.lumina.photoeditor.model.ExportFormat

/** Вспомогательные функции именования экспорта (системные пикеры запускаются через ActivityResultContracts). */
object FileDialogs {
    fun defaultExportName(displayName: String, format: ExportFormat): String {
        val stem = displayName.substringBeforeLast('.', missingDelimiterValue = displayName)
            .ifBlank { "photo" }
        return "${stem}_lumina.${format.extension}"
    }

    fun mimeTypeFor(format: ExportFormat): String = when (format) {
        ExportFormat.PNG -> "image/png"
        ExportFormat.JPEG -> "image/jpeg"
    }
}
