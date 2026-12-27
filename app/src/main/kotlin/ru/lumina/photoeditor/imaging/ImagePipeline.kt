package ru.lumina.photoeditor.imaging

import android.graphics.Bitmap
import ru.lumina.photoeditor.model.Adjustments
import ru.lumina.photoeditor.model.BackgroundStyle
import ru.lumina.photoeditor.model.LoadedImage
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Неразрушающий конвейер отрисовки.
 *
 * Порядок операций:
 *  1. Тон-кривая (экспозиция, света/тени, контраст, матовость) — через LUT 256 значений.
 *  2. Цвет (температура, оттенок, насыщенность).
 *  3. Подложка выбранного фона под полупрозрачные пиксели (если фон не прозрачный).
 *  4. Виньетка по итоговому кадру.
 *  5. Опциональное сплющивание альфы (для JPEG).
 */
object ImagePipeline {

    fun render(
        source: LoadedImage,
        adjustments: Adjustments,
        background: BackgroundStyle = BackgroundStyle.Transparent,
        flattenAlpha: Boolean = false,
        flattenColor: Int = 0xFFFFFFFF.toInt(),
        checkCancelled: () -> Unit = {},
    ): Bitmap {
        val image = source.image
        val width = image.width
        val height = image.height
        val pixels = IntArray(width * height)
        image.getPixels(pixels, 0, width, 0, 0, width, height)
        checkCancelled()

        val lut = buildToneLut(adjustments)
        val hasBackground = background !is BackgroundStyle.Transparent

        val saturationFactor = 1f + adjustments.saturation / 100f
        val warmth = adjustments.warmth / 100f
        val tint = adjustments.tint / 100f
        val warmR = 26f * warmth
        val warmG = 3f * warmth
        val warmB = -26f * warmth
        val tintR = 6f * tint
        val tintG = -20f * tint
        val tintB = 6f * tint
        val colorActive = adjustments.saturation != 0f || adjustments.warmth != 0f || adjustments.tint != 0f

        // --- 1–3. Тон, цвет и подложка -------------------------------------
        for (y in 0 until height) {
            if ((y and 63) == 0) checkCancelled()
            val rowStart = y * width
            for (x in 0 until width) {
                val index = rowStart + x
                val pixel = pixels[index]
                val alpha = (pixel ushr 24) and 0xFF

                if (!hasBackground && !flattenAlpha && alpha == 0) {
                    pixels[index] = 0
                    continue
                }

                var r = lut[(pixel ushr 16) and 0xFF].toFloat()
                var g = lut[(pixel ushr 8) and 0xFF].toFloat()
                var b = lut[pixel and 0xFF].toFloat()

                if (colorActive) {
                    r += warmR + tintR
                    g += warmG + tintG
                    b += warmB + tintB

                    val luma = 0.2126f * r + 0.7152f * g + 0.0722f * b
                    r = luma + (r - luma) * saturationFactor
                    g = luma + (g - luma) * saturationFactor
                    b = luma + (b - luma) * saturationFactor
                }

                val ri = r.roundToInt().coerceIn(0, 255)
                val gi = g.roundToInt().coerceIn(0, 255)
                val bi = b.roundToInt().coerceIn(0, 255)

                pixels[index] = if (hasBackground) {
                    val bg = backgroundColorAt(background, y, height)
                    when (alpha) {
                        255 -> (0xFF shl 24) or (ri shl 16) or (gi shl 8) or bi
                        0 -> bg
                        else -> {
                            val inv = 255 - alpha
                            val outR = (ri * alpha + ((bg ushr 16) and 0xFF) * inv + 127) / 255
                            val outG = (gi * alpha + ((bg ushr 8) and 0xFF) * inv + 127) / 255
                            val outB = (bi * alpha + (bg and 0xFF) * inv + 127) / 255
                            (0xFF shl 24) or (outR shl 16) or (outG shl 8) or outB
                        }
                    }
                } else {
                    (alpha shl 24) or (ri shl 16) or (gi shl 8) or bi
                }
            }
        }
        checkCancelled()

        // --- 4. Виньетка ---------------------------------------------------
        val vignetteAmount = adjustments.vignette / 100f
        if (vignetteAmount > 0f) {
            val cx = (width - 1) / 2f
            val cy = (height - 1) / 2f
            val maxDistance = sqrt(cx * cx + cy * cy).coerceAtLeast(0.0001f)

            for (y in 0 until height) {
                if ((y and 63) == 0) checkCancelled()
                val dy = (y - cy) / maxDistance
                val rowStart = y * width
                for (x in 0 until width) {
                    val index = rowStart + x
                    val pixel = pixels[index]
                    val alpha = (pixel ushr 24) and 0xFF
                    if (alpha == 0) {
                        pixels[index] = 0
                        continue
                    }
                    val dx = (x - cx) / maxDistance
                    val distance = sqrt(dx * dx + dy * dy)
                    val t = ((distance - 0.25f) / 0.70f).coerceIn(0f, 1f)
                    val smooth = t * t * (3f - 2f * t)
                    val factor = 1f - 0.72f * vignetteAmount * smooth

                    val r = (((pixel ushr 16) and 0xFF) * factor).roundToInt().coerceIn(0, 255)
                    val g = (((pixel ushr 8) and 0xFF) * factor).roundToInt().coerceIn(0, 255)
                    val b = ((pixel and 0xFF) * factor).roundToInt().coerceIn(0, 255)
                    pixels[index] = (alpha shl 24) or (r shl 16) or (g shl 8) or b
                }
            }
            checkCancelled()
        }

        // --- 5. Сплющивание альфы (JPEG) ------------------------------------
        if (flattenAlpha) {
            val fr = (flattenColor ushr 16) and 0xFF
            val fg = (flattenColor ushr 8) and 0xFF
            val fb = flattenColor and 0xFF
            for (index in pixels.indices) {
                val pixel = pixels[index]
                val alpha = (pixel ushr 24) and 0xFF
                if (alpha == 255) continue
                if (alpha == 0) {
                    pixels[index] = (0xFF shl 24) or (fr shl 16) or (fg shl 8) or fb
                    continue
                }
                val inv = 255 - alpha
                val r = (((pixel ushr 16) and 0xFF) * alpha + fr * inv + 127) / 255
                val g = (((pixel ushr 8) and 0xFF) * alpha + fg * inv + 127) / 255
                val b = ((pixel and 0xFF) * alpha + fb * inv + 127) / 255
                pixels[index] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
            }
            checkCancelled()
        }

        return Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888)
    }

    /**
     * 256-элементная таблица тональной коррекции.
     * Экспозиция: ±1.5 EV на весь диапазон слайдера.
     */
    private fun buildToneLut(adjustments: Adjustments): IntArray {
        val exposureFactor = 2.0.pow(adjustments.exposure / 100.0 * 1.5)
        val contrastFactor = 1.0 + adjustments.contrast / 100.0
        val highlights = adjustments.highlights / 100.0
        val shadows = adjustments.shadows / 100.0
        val fade = (adjustments.fade / 100.0).coerceIn(0.0, 1.0)

        return IntArray(256) { input ->
            var value = input / 255.0
            value *= exposureFactor

            val clipped = value.coerceIn(0.0, 1.0)
            val highlightWeight = clipped * clipped
            val shadowWeight = (1.0 - clipped) * (1.0 - clipped)
            value += highlights * 0.30 * highlightWeight
            value += shadows * 0.30 * shadowWeight

            value = 0.5 + (value - 0.5) * contrastFactor
            value = value.coerceIn(0.0, 1.0)

            // Матовость: поднимаем чёрную точку и слегка приглушаем белое.
            value = value * (1.0 - 0.16 * fade) + 0.10 * fade
            (value.coerceIn(0.0, 1.0) * 255.0).roundToInt()
        }
    }

    private fun backgroundColorAt(style: BackgroundStyle, y: Int, height: Int): Int =
        when (style) {
            BackgroundStyle.Transparent -> 0
            is BackgroundStyle.Solid -> 0xFF000000.toInt() or (style.argb and 0x00FFFFFF)
            is BackgroundStyle.VerticalGradient -> {
                val t = if (height <= 1) 0f else y.toFloat() / (height - 1).toFloat()
                lerpArgb(style.topArgb, style.bottomArgb, t)
            }
        }

    private fun lerpArgb(from: Int, to: Int, t: Float): Int {
        val inv = 1f - t
        val r = (((from ushr 16) and 0xFF) * inv + ((to ushr 16) and 0xFF) * t).roundToInt().coerceIn(0, 255)
        val g = (((from ushr 8) and 0xFF) * inv + ((to ushr 8) and 0xFF) * t).roundToInt().coerceIn(0, 255)
        val b = ((from and 0xFF) * inv + (to and 0xFF) * t).roundToInt().coerceIn(0, 255)
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }
}
