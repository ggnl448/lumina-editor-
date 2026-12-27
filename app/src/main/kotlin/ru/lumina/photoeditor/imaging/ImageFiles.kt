package ru.lumina.photoeditor.imaging

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.net.Uri
import android.provider.OpenableColumns
import androidx.exifinterface.media.ExifInterface
import ru.lumina.photoeditor.model.ExportFormat
import ru.lumina.photoeditor.model.ImageBundle
import ru.lumina.photoeditor.model.LoadedImage
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

class ImageLoadException(message: String) : Exception(message)

/**
 * Чтение, масштабирование и кодирование изображений на Android.
 * Все растровые данные — Bitmap.Config.ARGB_8888.
 */
object ImageFiles {
    /** Максимальная сторона изображения, используемого для живого превью. */
    const val PREVIEW_MAX_EDGE = 1280

    /** Максимальная сторона исходника после импорта (большие фото уменьшаются). */
    const val MAX_INPUT_EDGE = 2560

    /** Максимальное количество пикселей исходника после импорта. */
    const val MAX_INPUT_PIXELS = 8_000_000L

    /** Максимальная сторона изображения, отправляемого ИИ-сервису. */
    const val AI_INPUT_MAX_EDGE = 1536

    private const val MAX_FILE_BYTES = 120L * 1024 * 1024

    // ---------------------------------------------------------------------
    // Загрузка
    // ---------------------------------------------------------------------

    fun loadBundle(context: Context, uri: Uri): ImageBundle {
        val resolver = context.contentResolver
        val fileName = queryDisplayName(context, uri) ?: "photo.jpg"

        val bytes = resolver.openInputStream(uri)?.use { input ->
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(16 * 1024)
            var total = 0L
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                total += read
                if (total > MAX_FILE_BYTES) {
                    val mb = total / (1024 * 1024)
                    throw ImageLoadException("Файл слишком большой ($mb МБ). Максимальный размер — 120 МБ.")
                }
                out.write(buffer, 0, read)
            }
            out.toByteArray()
        } ?: throw ImageLoadException("Не удалось открыть выбранный файл.")

        if (bytes.isEmpty()) {
            throw ImageLoadException("Выбранный файл пуст.")
        }

        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, boundsOpts)
        if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) {
            throw ImageLoadException(
                "Формат файла не поддерживается или файл повреждён.\n" +
                    "Откройте PNG, JPG, WebP, BMP или GIF.",
            )
        }

        var sampleSize = 1
        val maxEdge = max(boundsOpts.outWidth, boundsOpts.outHeight)
        while (maxEdge / (sampleSize * 2) >= MAX_INPUT_EDGE) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }

        val decoded = try {
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)
        } catch (e: Exception) {
            throw ImageLoadException("Не удалось прочитать изображение: ${e.message ?: "файл повреждён"}")
        } ?: throw ImageLoadException(
            "Формат файла не поддерживается или файл повреждён.\n" +
                "Откройте PNG, JPG, WebP, BMP или GIF.",
        )

        val orientation = readExifOrientation(bytes)
        var normalized = normalizeToArgb(decoded)
        if (orientation in 2..8) {
            normalized = applyExifOrientation(normalized, orientation)
        }

        val (limited, wasLimited) = limitSize(normalized)
        val downscaled = sampleSize > 1 || wasLimited
        val previewImage = makePreview(limited)
        return ImageBundle(
            fileName = fileName,
            sourceUri = uri,
            image = LoadedImage(limited),
            preview = LoadedImage(previewImage),
            downscaled = downscaled,
        )
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? = try {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx)?.takeIf { it.isNotBlank() } else null
                } else {
                    null
                }
            }
    } catch (_: Exception) {
        uri.lastPathSegment?.substringAfterLast('/')
    }

    private fun readExifOrientation(bytes: ByteArray): Int = try {
        ExifInterface(ByteArrayInputStream(bytes)).getAttributeInt(
            ExifInterface.TAG_ORIENTATION,
            ExifInterface.ORIENTATION_NORMAL,
        )
    } catch (_: Exception) {
        ExifInterface.ORIENTATION_NORMAL
    }

    private fun normalizeToArgb(source: Bitmap): Bitmap {
        if (source.config == Bitmap.Config.ARGB_8888 && source.isMutable.not()) {
            return source
        }
        if (source.config == Bitmap.Config.ARGB_8888) return source
        return source.copy(Bitmap.Config.ARGB_8888, false)
            ?: Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888).also { dst ->
                Canvas(dst).drawBitmap(source, 0f, 0f, null)
            }
    }

    /**
     * Приводит пиксели к правильной ориентации согласно EXIF (тег 0x0112).
     * Поддерживаются все 8 значений ориентации.
     */
    private fun applyExifOrientation(source: Bitmap, orientation: Int): Bitmap {
        val w = source.width
        val h = source.height
        val swapAxes = orientation in 5..8
        val dstW = if (swapAxes) h else w
        val dstH = if (swapAxes) w else h

        val srcPixels = IntArray(w * h)
        source.getPixels(srcPixels, 0, w, 0, 0, w, h)
        val dstPixels = IntArray(dstW * dstH)
        var index = 0

        for (y in 0 until h) {
            for (x in 0 until w) {
                var nx = x
                var ny = y
                when (orientation) {
                    2 -> nx = w - 1 - x
                    3 -> {
                        nx = w - 1 - x
                        ny = h - 1 - y
                    }
                    4 -> ny = h - 1 - y
                    5 -> {
                        nx = y
                        ny = x
                    }
                    6 -> {
                        nx = h - 1 - y
                        ny = x
                    }
                    7 -> {
                        nx = h - 1 - y
                        ny = w - 1 - x
                    }
                    8 -> {
                        nx = y
                        ny = w - 1 - x
                    }
                }
                dstPixels[ny * dstW + nx] = srcPixels[index]
                index++
            }
        }

        return Bitmap.createBitmap(dstPixels, dstW, dstH, Bitmap.Config.ARGB_8888)
    }

    private fun limitSize(source: Bitmap): Pair<Bitmap, Boolean> {
        val w = source.width.toDouble()
        val h = source.height.toDouble()
        if (w <= 0.0 || h <= 0.0) throw ImageLoadException("Изображение имеет некорректный размер.")

        val scale = min(
            1.0,
            min(
                MAX_INPUT_EDGE / w,
                min(MAX_INPUT_EDGE / h, sqrt(MAX_INPUT_PIXELS.toDouble() / (w * h))),
            ),
        )
        if (scale >= 0.9999) return source to false

        val targetW = max(1, (w * scale).roundToInt())
        val targetH = max(1, (h * scale).roundToInt())
        return resizeImage(source, targetW, targetH) to true
    }

    // ---------------------------------------------------------------------
    // Масштабирование
    // ---------------------------------------------------------------------

    /** Уменьшенная копия для быстрого превью; для небольших изображений возвращает исходник. */
    fun makePreview(image: Bitmap): Bitmap {
        val maxEdge = max(image.width, image.height)
        if (maxEdge <= PREVIEW_MAX_EDGE) return image
        val scale = PREVIEW_MAX_EDGE.toDouble() / maxEdge
        val w = max(1, (image.width * scale).roundToInt())
        val h = max(1, (image.height * scale).roundToInt())
        return resizeImage(image, w, h)
    }

    /** Вписывает изображение в квадрат maxEdge × maxEdge с сохранением пропорций. */
    fun fitWithin(image: Bitmap, maxEdge: Int): Bitmap {
        val longest = max(image.width, image.height)
        if (longest <= maxEdge) return image
        val scale = maxEdge.toDouble() / longest
        val w = max(1, (image.width * scale).roundToInt())
        val h = max(1, (image.height * scale).roundToInt())
        return resizeImage(image, w, h)
    }

    /**
     * Качественное изменение размера ARGB-изображения: при сильном уменьшении
     * используется поэтапное деление пополам, затем финальная билинейная фильтрация.
     */
    fun resizeImage(source: Bitmap, targetWidth: Int, targetHeight: Int): Bitmap {
        require(targetWidth > 0 && targetHeight > 0) { "Размер должен быть положительным" }
        if (source.width == targetWidth && source.height == targetHeight) return source

        var current = source
        var currentW = source.width
        var currentH = source.height

        while (currentW / 2 >= targetWidth && currentH / 2 >= targetHeight) {
            currentW /= 2
            currentH /= 2
            current = Bitmap.createScaledBitmap(current, currentW, currentH, true)
        }
        return Bitmap.createScaledBitmap(current, targetWidth, targetHeight, true)
    }

    // ---------------------------------------------------------------------
    // Кодирование и декодирование
    // ---------------------------------------------------------------------

    fun encodePng(image: Bitmap): ByteArray {
        val out = ByteArrayOutputStream()
        if (!image.compress(Bitmap.CompressFormat.PNG, 100, out)) {
            throw IllegalStateException("PNG-кодировщик недоступен.")
        }
        return out.toByteArray()
    }

    fun encodeJpeg(image: Bitmap, quality: Float): ByteArray {
        val rgb = toRgbOnWhite(image)
        val out = ByteArrayOutputStream()
        val qualityInt = (quality.coerceIn(0.1f, 1.0f) * 100f).roundToInt().coerceIn(10, 100)
        if (!rgb.compress(Bitmap.CompressFormat.JPEG, qualityInt, out)) {
            throw IllegalStateException("JPEG-кодировщик недоступен.")
        }
        return out.toByteArray()
    }

    fun encode(image: Bitmap, format: ExportFormat, jpegQuality: Float): ByteArray =
        when (format) {
            ExportFormat.PNG -> encodePng(image)
            ExportFormat.JPEG -> encodeJpeg(image, jpegQuality)
        }

    fun toRgbOnWhite(image: Bitmap): Bitmap {
        val rgb = Bitmap.createBitmap(image.width, image.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(rgb)
        canvas.drawColor(Color.WHITE)
        canvas.drawBitmap(image, 0f, 0f, null)
        return rgb
    }

    /** Декодирует PNG-маску от ИИ-сервиса в массив яркостей 0..255. */
    data class GrayMask(val width: Int, val height: Int, val values: ByteArray)

    fun decodeMask(pngBytes: ByteArray): GrayMask {
        val decoded = BitmapFactory.decodeByteArray(pngBytes, 0, pngBytes.size)
            ?: throw IllegalStateException("ИИ-сервис вернул повреждённую маску.")
        val width = decoded.width
        val height = decoded.height
        if (width <= 0 || height <= 0) {
            throw IllegalStateException("ИИ-сервис вернул маску некорректного размера.")
        }
        val pixels = IntArray(width * height)
        decoded.getPixels(pixels, 0, width, 0, 0, width, height)
        val values = ByteArray(width * height)
        for (i in pixels.indices) {
            val argb = pixels[i]
            val r = (argb ushr 16) and 0xFF
            val g = (argb ushr 8) and 0xFF
            val b = argb and 0xFF
            values[i] = ((r * 299 + g * 587 + b * 114 + 500) / 1000).toByte()
        }
        return GrayMask(width, height, values)
    }

    /**
     * Билинейное масштабирование серой маски (обычно из разрешения ИИ
     * в полное разрешение исходника).
     */
    fun resizeMask(mask: GrayMask, targetWidth: Int, targetHeight: Int): GrayMask {
        require(targetWidth > 0 && targetHeight > 0) { "Размер маски должен быть положительным" }
        if (mask.width == targetWidth && mask.height == targetHeight) return mask

        val srcW = mask.width
        val srcH = mask.height
        val src = mask.values
        val dst = ByteArray(targetWidth * targetHeight)

        val scaleX = srcW.toFloat() / targetWidth.toFloat()
        val scaleY = srcH.toFloat() / targetHeight.toFloat()
        val maxSx = (srcW - 1).toFloat()
        val maxSy = (srcH - 1).toFloat()

        for (y in 0 until targetHeight) {
            val sy = ((y + 0.5f) * scaleY - 0.5f).coerceIn(0f, maxSy)
            val y0 = sy.toInt().coerceIn(0, srcH - 1)
            val y1 = min(y0 + 1, srcH - 1)
            val fy = sy - y0.toFloat()
            val rowOffset = y * targetWidth
            val srcRow0 = y0 * srcW
            val srcRow1 = y1 * srcW

            for (x in 0 until targetWidth) {
                val sx = ((x + 0.5f) * scaleX - 0.5f).coerceIn(0f, maxSx)
                val x0 = sx.toInt().coerceIn(0, srcW - 1)
                val x1 = min(x0 + 1, srcW - 1)
                val fx = sx - x0.toFloat()

                val topLeft = src[srcRow0 + x0].toInt() and 0xFF
                val topRight = src[srcRow0 + x1].toInt() and 0xFF
                val bottomLeft = src[srcRow1 + x0].toInt() and 0xFF
                val bottomRight = src[srcRow1 + x1].toInt() and 0xFF

                val top = topLeft * (1f - fx) + topRight * fx
                val bottom = bottomLeft * (1f - fx) + bottomRight * fx
                dst[rowOffset + x] = (top * (1f - fy) + bottom * fy).roundToInt().coerceIn(0, 255).toByte()
            }
        }
        return GrayMask(targetWidth, targetHeight, dst)
    }

    /**
     * Применяет маску к альфа-каналу изображения (мультипликативно).
     * Возвращает новый ARGB_8888 Bitmap, исходник не изменяется.
     */
    fun applyAlphaMask(base: Bitmap, mask: GrayMask): Bitmap {
        require(base.width == mask.width && base.height == mask.height) {
            "Размер маски ${mask.width}×${mask.height} не совпадает с изображением ${base.width}×${base.height}"
        }
        val w = base.width
        val h = base.height
        val pixels = IntArray(w * h)
        base.getPixels(pixels, 0, w, 0, 0, w, h)
        val values = mask.values

        for (i in pixels.indices) {
            val pixel = pixels[i]
            val sourceAlpha = (pixel ushr 24) and 0xFF
            val maskValue = values[i].toInt() and 0xFF
            val alpha = (sourceAlpha * maskValue + 127) / 255
            pixels[i] = if (alpha <= 0) {
                0
            } else {
                (pixel and 0x00FFFFFF) or (alpha shl 24)
            }
        }

        return Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888)
    }
}
