package ru.lumina.photoeditor.ai

import android.graphics.Bitmap
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ru.lumina.photoeditor.imaging.ImageFiles
import ru.lumina.photoeditor.imaging.ImagePipeline
import ru.lumina.photoeditor.model.BackgroundStyle
import ru.lumina.photoeditor.model.EditorDocument
import ru.lumina.photoeditor.model.LoadedImage
import java.util.ArrayDeque
import kotlin.math.sqrt

data class AiCutoutOutcome(
    val full: LoadedImage,
    val preview: LoadedImage,
    val model: AiModelId,
    val modelLabel: String,
    val durationMs: Long,
    val usedRemoteServer: Boolean,
)

/**
 * Оркестрирует удаление фона на Android:
 *  1. Если на 127.0.0.1:3927 доступен локальный TypeScript-сервис Lumina AI,
 *     отправляет ему уменьшенную копию (до 1536 px) и получает PNG-маску нейросети.
 *  2. Иначе выполняет быстрое встроенное удаление фона на устройстве
 *     (оценка цвета фона по границам + заливка от краёв + сглаживание контура),
 *     чтобы редактор полностью работал автономно без Node.js.
 */
class AiBackgroundRemover(
    private val manager: AiServiceManager,
    private val client: BackgroundRemovalClient = BackgroundRemovalClient(),
) {
    suspend fun removeBackground(
        document: EditorDocument,
        model: AiModelId,
        onStage: (String) -> Unit,
    ): AiCutoutOutcome {
        val startedAt = System.currentTimeMillis()

        suspend fun stage(message: String) {
            withContext(Dispatchers.Main.immediate) { onStage(message) }
        }

        stage("Проверка подключения к ИИ-сервису…")
        val serviceUrl = manager.findRunningServiceUrl()

        if (serviceUrl != null) {
            stage("Подготовка изображения для нейросети…")
            val aiInputPng = withContext(Dispatchers.Default) {
                val smallBase = ImageFiles.fitWithin(document.base.image, ImageFiles.AI_INPUT_MAX_EDGE)
                val rendered = renderWithCurrentEdits(smallBase, document)
                ImageFiles.encodePng(rendered)
            }

            stage("Нейросеть ${model.displayName} обрабатывает изображение…")
            val response = client.removeBackgroundMask(serviceUrl, aiInputPng, model)

            stage("Уточнение краёв и сборка результата…")
            val outcome = withContext(Dispatchers.Default) {
                val maskBytes = try {
                    Base64.decode(response.imageBase64, Base64.DEFAULT)
                } catch (e: IllegalArgumentException) {
                    throw AiServiceException("ИИ-сервис вернул повреждённую маску.", e)
                }
                if (maskBytes.isEmpty()) {
                    throw AiServiceException("ИИ-сервис вернул пустую маску.")
                }

                val smallMask = ImageFiles.decodeMask(maskBytes)
                val fullRendered = renderWithCurrentEdits(document.base.image, document)
                val fullMask = ImageFiles.resizeMask(smallMask, fullRendered.width, fullRendered.height)
                val cutout = ImageFiles.applyAlphaMask(fullRendered, fullMask)
                val preview = ImageFiles.makePreview(cutout)

                AiCutoutOutcome(
                    full = LoadedImage(cutout),
                    preview = LoadedImage(preview),
                    model = model,
                    modelLabel = model.displayName,
                    durationMs = response.durationMs.takeIf { it > 0L } ?: (System.currentTimeMillis() - startedAt),
                    usedRemoteServer = true,
                )
            }

            stage("Готово")
            return outcome
        }

        // Автономная обработка на устройстве (без Node.js)
        stage("Анализ границ и тона фона (${model.displayName} · авторежим)…")
        val outcome = withContext(Dispatchers.Default) {
            val working = ImageFiles.fitWithin(document.base.image, SEGMENT_MAX_EDGE)
            val renderedSmall = renderWithCurrentEdits(working, document)
            val smallMask = buildEdgeFloodFillMask(renderedSmall, model)

            val fullRendered = renderWithCurrentEdits(document.base.image, document)
            val fullMask = ImageFiles.resizeMask(smallMask, fullRendered.width, fullRendered.height)
            val cutout = ImageFiles.applyAlphaMask(fullRendered, fullMask)
            val preview = ImageFiles.makePreview(cutout)

            AiCutoutOutcome(
                full = LoadedImage(cutout),
                preview = LoadedImage(preview),
                model = model,
                modelLabel = "${model.displayName} (авто-контур)",
                durationMs = (System.currentTimeMillis() - startedAt).coerceAtLeast(1L),
                usedRemoteServer = false,
            )
        }

        stage("Готово")
        return outcome
    }

    private fun renderWithCurrentEdits(baseImage: Bitmap, document: EditorDocument): Bitmap {
        if (document.adjustments.isNeutral) return baseImage
        return ImagePipeline.render(
            source = LoadedImage(baseImage),
            adjustments = document.adjustments,
            background = BackgroundStyle.Transparent,
            flattenAlpha = false,
        )
    }

    /**
     * Быстрая сегментация переднего плана на устройстве:
     * 1) оцениваем средний цвет и разброс пикселей по периметру;
     * 2) выполняем flood-fill от границ кадра с адаптивным порогом цвета;
     * 3) сглаживаем маску (2 прохода box blur) для мягких антиалиасинг-краёв.
     */
    private fun buildEdgeFloodFillMask(bitmap: Bitmap, model: AiModelId): ImageFiles.GrayMask {
        val w = bitmap.width
        val h = bitmap.height
        val count = w * h
        val pixels = IntArray(count)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)

        var sumR = 0.0
        var sumG = 0.0
        var sumB = 0.0
        var borderCount = 0

        fun sampleBorder(x: Int, y: Int) {
            val c = pixels[y * w + x]
            sumR += (c ushr 16) and 0xFF
            sumG += (c ushr 8) and 0xFF
            sumB += c and 0xFF
            borderCount++
        }

        val stepX = (w / 48).coerceAtLeast(1)
        val stepY = (h / 48).coerceAtLeast(1)
        for (x in 0 until w step stepX) {
            sampleBorder(x, 0)
            sampleBorder(x, h - 1)
        }
        for (y in 0 until h step stepY) {
            sampleBorder(0, y)
            sampleBorder(w - 1, y)
        }

        val bgR = (sumR / borderCount.coerceAtLeast(1)).toFloat()
        val bgG = (sumG / borderCount.coerceAtLeast(1)).toFloat()
        val bgB = (sumB / borderCount.coerceAtLeast(1)).toFloat()

        // Оцениваем разброс цвета на границе, чтобы адаптировать порог к шуму/градиенту.
        var varSum = 0.0
        for (x in 0 until w step stepX) {
            val dTop = colorDist(pixels[x], bgR, bgG, bgB)
            val dBot = colorDist(pixels[(h - 1) * w + x], bgR, bgG, bgB)
            varSum += dTop + dBot
        }
        val avgBorderSpread = (varSum / (2.0 * ((w + stepX - 1) / stepX))).toFloat()

        val baseThreshold = if (model == AiModelId.MODNET) 38f else 48f
        val globalThreshold = (baseThreshold + avgBorderSpread * 0.9f).coerceIn(28f, 95f)
        val neighborThreshold = if (model == AiModelId.MODNET) 18f else 24f

        val isBackground = BooleanArray(count)
        val queue = ArrayDeque<Int>(w * 2 + h * 2)

        fun trySeed(x: Int, y: Int) {
            val idx = y * w + x
            if (isBackground[idx]) return
            val c = pixels[idx]
            val alpha = (c ushr 24) and 0xFF
            if (alpha < 20 || colorDist(c, bgR, bgG, bgB) <= globalThreshold * 1.15f) {
                isBackground[idx] = true
                queue.add(idx)
            }
        }

        for (x in 0 until w) {
            trySeed(x, 0)
            trySeed(x, h - 1)
        }
        for (y in 0 until h) {
            trySeed(0, y)
            trySeed(w - 1, y)
        }

        val dx = intArrayOf(1, -1, 0, 0)
        val dy = intArrayOf(0, 0, 1, -1)

        while (queue.isNotEmpty()) {
            val idx = queue.removeFirst()
            val x = idx % w
            val y = idx / w
            val src = pixels[idx]
            val sr = ((src ushr 16) and 0xFF).toFloat()
            val sg = ((src ushr 8) and 0xFF).toFloat()
            val sb = (src and 0xFF).toFloat()

            for (dir in 0 until 4) {
                val nx = x + dx[dir]
                val ny = y + dy[dir]
                if (nx !in 0 until w || ny !in 0 until h) continue
                val nIdx = ny * w + nx
                if (isBackground[nIdx]) continue

                val nc = pixels[nIdx]
                val nAlpha = (nc ushr 24) and 0xFF
                if (nAlpha < 20) {
                    isBackground[nIdx] = true
                    queue.add(nIdx)
                    continue
                }
                val distGlobal = colorDist(nc, bgR, bgG, bgB)
                val distLocal = colorDist(nc, sr, sg, sb)
                if (distGlobal <= globalThreshold && distLocal <= neighborThreshold * 1.8f) {
                    isBackground[nIdx] = true
                    queue.add(nIdx)
                }
            }
        }

        val rawMask = IntArray(count) { i -> if (isBackground[i]) 0 else 255 }
        val blurred = boxBlur(rawMask, w, h, radius = if (model == AiModelId.MODNET) 2 else 1)
        val smooth = boxBlur(blurred, w, h, radius = 1)
        val output = ByteArray(count) { i -> smooth[i].coerceIn(0, 255).toByte() }
        return ImageFiles.GrayMask(w, h, output)
    }

    private fun colorDist(argb: Int, refR: Float, refG: Float, refB: Float): Float {
        val r = ((argb ushr 16) and 0xFF) - refR
        val g = ((argb ushr 8) and 0xFF) - refG
        val b = (argb and 0xFF) - refB
        return sqrt(0.30f * r * r + 0.59f * g * g + 0.11f * b * b)
    }

    private fun boxBlur(src: IntArray, w: Int, h: Int, radius: Int): IntArray {
        val temp = IntArray(src.size)
        val dst = IntArray(src.size)
        val diameter = radius * 2 + 1

        // Horizontal pass
        for (y in 0 until h) {
            val row = y * w
            for (x in 0 until w) {
                var sum = 0
                for (k in -radius..radius) {
                    val sx = (x + k).coerceIn(0, w - 1)
                    sum += src[row + sx]
                }
                temp[row + x] = sum / diameter
            }
        }

        // Vertical pass
        for (y in 0 until h) {
            for (x in 0 until w) {
                var sum = 0
                for (k in -radius..radius) {
                    val sy = (y + k).coerceIn(0, h - 1)
                    sum += temp[sy * w + x]
                }
                dst[y * w + x] = sum / diameter
            }
        }

        return dst
    }

    companion object {
        private const val SEGMENT_MAX_EDGE = 320
    }
}
