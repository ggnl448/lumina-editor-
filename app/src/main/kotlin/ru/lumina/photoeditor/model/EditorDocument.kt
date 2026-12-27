package ru.lumina.photoeditor.model

import android.graphics.Bitmap
import android.net.Uri

/**
 * Неизменяемая обёртка над растровым изображением.
 * Bitmap внутри не модифицируется — все операции создают новый объект.
 */
data class LoadedImage(
    val image: Bitmap,
    val width: Int = image.width,
    val height: Int = image.height,
) {
    val aspectRatio: Float
        get() = width.toFloat() / height.coerceAtLeast(1).toFloat()
}

/** Результат чтения файла через ContentResolver. */
data class ImageBundle(
    val fileName: String,
    val sourceUri: Uri?,
    val image: LoadedImage,
    val preview: LoadedImage,
    val downscaled: Boolean,
)

/**
 * Полное состояние документа.
 *
 * Геометрические операции (поворот, отражение, кадрирование) и удаление фона
 * «запекаются» в base/previewBase. Параметры коррекции и фон применяются
 * динамически поверх base при отрисовке и экспорте.
 */
data class EditorDocument(
    val sourceUri: Uri?,
    val displayName: String,
    val original: LoadedImage,
    val originalPreview: LoadedImage,
    val base: LoadedImage,
    val previewBase: LoadedImage,
    val adjustments: Adjustments = Adjustments(),
    val presetId: String? = Presets.ORIGINAL_ID,
    val background: BackgroundStyle = BackgroundStyle.Transparent,
    /** Не null, если фон уже удалён ИИ; значение — название использованной модели. */
    val cutoutModel: String? = null,
    /** Пропорции последнего применённого кадрирования (для подсветки чипа в UI). */
    val cropRatioId: String? = null,
) {
    val width: Int get() = base.width
    val height: Int get() = base.height
    val cutoutAvailable: Boolean get() = cutoutModel != null

    /** Фон имеет смысл только после удаления фона. */
    val effectiveBackground: BackgroundStyle
        get() = if (cutoutAvailable) background else BackgroundStyle.Transparent

    val hasTransparentBackground: Boolean
        get() = effectiveBackground is BackgroundStyle.Transparent

    val isModified: Boolean
        get() = cutoutModel != null ||
            !adjustments.isNeutral ||
            base.image !== original.image ||
            background !is BackgroundStyle.Transparent ||
            cropRatioId != null

    /** Сброс всех правок к исходному изображению (сам исходник не меняется). */
    fun restored(): EditorDocument = copy(
        base = original,
        previewBase = originalPreview,
        adjustments = Adjustments(),
        presetId = Presets.ORIGINAL_ID,
        background = BackgroundStyle.Transparent,
        cutoutModel = null,
        cropRatioId = null,
    )
}
