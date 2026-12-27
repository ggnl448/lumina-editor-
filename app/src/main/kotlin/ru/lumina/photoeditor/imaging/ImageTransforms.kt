package ru.lumina.photoeditor.imaging

import android.graphics.Bitmap
import kotlin.math.abs
import kotlin.math.roundToInt

/** Геометрические преобразования. Все методы возвращают новый ARGB_8888 Bitmap. */
object ImageTransforms {

    fun rotateClockwise(source: Bitmap): Bitmap {
        val w = source.width
        val h = source.height
        val src = IntArray(w * h)
        source.getPixels(src, 0, w, 0, 0, w, h)
        val dst = IntArray(w * h)
        val dstW = h

        for (y in 0 until h) {
            val srcRow = y * w
            for (x in 0 until w) {
                dst[x * dstW + (h - 1 - y)] = src[srcRow + x]
            }
        }

        return Bitmap.createBitmap(dst, h, w, Bitmap.Config.ARGB_8888)
    }

    fun rotateCounterClockwise(source: Bitmap): Bitmap {
        val w = source.width
        val h = source.height
        val src = IntArray(w * h)
        source.getPixels(src, 0, w, 0, 0, w, h)
        val dst = IntArray(w * h)
        val dstW = h

        for (y in 0 until h) {
            val srcRow = y * w
            for (x in 0 until w) {
                dst[(w - 1 - x) * dstW + y] = src[srcRow + x]
            }
        }

        return Bitmap.createBitmap(dst, h, w, Bitmap.Config.ARGB_8888)
    }

    fun flipHorizontal(source: Bitmap): Bitmap {
        val w = source.width
        val h = source.height
        val src = IntArray(w * h)
        source.getPixels(src, 0, w, 0, 0, w, h)
        val dst = IntArray(w * h)

        for (y in 0 until h) {
            val rowStart = y * w
            for (x in 0 until w) {
                dst[rowStart + (w - 1 - x)] = src[rowStart + x]
            }
        }

        return Bitmap.createBitmap(dst, w, h, Bitmap.Config.ARGB_8888)
    }

    fun flipVertical(source: Bitmap): Bitmap {
        val w = source.width
        val h = source.height
        val src = IntArray(w * h)
        source.getPixels(src, 0, w, 0, 0, w, h)
        val dst = IntArray(w * h)

        for (y in 0 until h) {
            System.arraycopy(src, y * w, dst, (h - 1 - y) * w, w)
        }

        return Bitmap.createBitmap(dst, w, h, Bitmap.Config.ARGB_8888)
    }

    /** Прямоугольное кадрирование с координатами в пикселях исходника. */
    fun crop(source: Bitmap, x: Int, y: Int, width: Int, height: Int): Bitmap {
        val sx = x.coerceIn(0, source.width - 1)
        val sy = y.coerceIn(0, source.height - 1)
        val cw = width.coerceAtLeast(1).coerceAtMost(source.width - sx)
        val ch = height.coerceAtLeast(1).coerceAtMost(source.height - sy)
        val cropped = Bitmap.createBitmap(source, sx, sy, cw, ch)
        return if (cropped === source) cropped.copy(Bitmap.Config.ARGB_8888, false) else cropped
    }

    /**
     * Кадрирует изображение по центру под заданное соотношение сторон.
     * Возвращает null, если пропорции уже совпадают (с точностью 0.4%).
     */
    fun cropToAspectRatio(source: Bitmap, ratio: Double): Bitmap? {
        if (ratio <= 0.0) return null
        val w = source.width
        val h = source.height
        val current = w.toDouble() / h.toDouble()

        if (abs(current - ratio) / ratio < 0.004) return null

        val targetW: Int
        val targetH: Int
        if (ratio > current) {
            targetW = (h * ratio).roundToInt().coerceIn(1, w)
            targetH = h
        } else {
            targetW = w
            targetH = (w / ratio).roundToInt().coerceIn(1, h)
        }

        val x = (w - targetW) / 2
        val y = (h - targetH) / 2
        return crop(source, x, y, targetW, targetH)
    }
}
