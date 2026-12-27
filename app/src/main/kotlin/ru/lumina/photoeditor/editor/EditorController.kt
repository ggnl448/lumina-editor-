package ru.lumina.photoeditor.editor

import android.graphics.Bitmap
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import ru.lumina.photoeditor.ai.AiCutoutOutcome
import ru.lumina.photoeditor.imaging.ImageFiles
import ru.lumina.photoeditor.imaging.ImageTransforms
import ru.lumina.photoeditor.model.Adjustments
import ru.lumina.photoeditor.model.BackgroundStyle
import ru.lumina.photoeditor.model.CropRatio
import ru.lumina.photoeditor.model.EditorDocument
import ru.lumina.photoeditor.model.FilterPreset
import ru.lumina.photoeditor.model.ImageBundle
import ru.lumina.photoeditor.model.LoadedImage
import ru.lumina.photoeditor.model.Presets

/**
 * Единый источник состояния редактора.
 */
class EditorController {
    var document by mutableStateOf<EditorDocument?>(null)
        private set

    private val undoStack = mutableStateListOf<EditorDocument>()
    private val redoStack = mutableStateListOf<EditorDocument>()
    private var historyAnchor: EditorDocument? = null

    val canUndo: Boolean
        get() {
            val current = document ?: return false
            return undoStack.isNotEmpty() || current != historyAnchor
        }

    val canRedo: Boolean
        get() {
            val current = document ?: return false
            return redoStack.isNotEmpty() && current == historyAnchor
        }

    // ---------------------------------------------------------------------
    // Загрузка документа
    // ---------------------------------------------------------------------

    fun load(bundle: ImageBundle) {
        val initial = EditorDocument(
            sourceUri = bundle.sourceUri,
            displayName = bundle.fileName,
            original = bundle.image,
            originalPreview = bundle.preview,
            base = bundle.image,
            previewBase = bundle.preview,
        )
        undoStack.clear()
        redoStack.clear()
        document = initial
        historyAnchor = initial
    }

    // ---------------------------------------------------------------------
    // История и живые правки
    // ---------------------------------------------------------------------

    /** Меняет документ без немедленной записи в историю (для перетаскивания слайдера). */
    fun previewEdit(transform: (EditorDocument) -> EditorDocument) {
        val current = document ?: return
        document = transform(current)
    }

    /** Фиксирует текущее «живое» состояние как один шаг истории. */
    fun commitPreview() {
        val current = document ?: return
        val anchor = historyAnchor
        if (anchor == null) {
            historyAnchor = current
            return
        }
        if (current == anchor) return

        pushUndo(anchor)
        historyAnchor = current
    }

    /** Дискретная правка: фиксирует предыдущее состояние и применяет изменение. */
    fun performEdit(transform: (EditorDocument) -> EditorDocument) {
        val current = document ?: return
        commitPreview()
        val before = document ?: return
        val next = transform(before)
        if (next == before) return

        pushUndo(before)
        document = next
        historyAnchor = next
    }

    private fun pushUndo(snapshot: EditorDocument) {
        undoStack.add(snapshot)
        while (undoStack.size > MAX_HISTORY) {
            undoStack.removeAt(0)
        }
        redoStack.clear()
    }

    fun undo() {
        val current = document ?: return
        if (current != historyAnchor) {
            commitPreview()
        }
        if (undoStack.isEmpty()) return

        val anchor = historyAnchor ?: current
        val previous = undoStack.removeAt(undoStack.lastIndex)
        redoStack.add(anchor)
        document = previous
        historyAnchor = previous
    }

    fun redo() {
        val current = document ?: return
        if (current != historyAnchor) {
            commitPreview()
            return
        }
        if (redoStack.isEmpty()) return

        val next = redoStack.removeAt(redoStack.lastIndex)
        undoStack.add(current)
        while (undoStack.size > MAX_HISTORY) {
            undoStack.removeAt(0)
        }
        document = next
        historyAnchor = next
    }

    // ---------------------------------------------------------------------
    // Коррекция и пресеты
    // ---------------------------------------------------------------------

    fun previewAdjustments(updated: Adjustments) {
        val current = document ?: return
        val nextPresetId = if (updated == current.adjustments) current.presetId else null
        previewEdit { it.copy(adjustments = updated, presetId = nextPresetId) }
    }

    fun applyPreset(preset: FilterPreset) {
        performEdit { doc ->
            doc.copy(adjustments = preset.adjustments, presetId = preset.id)
        }
    }

    fun resetAdjustments() {
        performEdit { doc ->
            doc.copy(adjustments = Adjustments(), presetId = Presets.ORIGINAL_ID)
        }
    }

    /** Сброс всех правок к исходному изображению. Шаг отменяется через Undo. */
    fun resetAll() {
        performEdit { doc -> doc.restored() }
    }

    // ---------------------------------------------------------------------
    // Фон
    // ---------------------------------------------------------------------

    fun setBackground(style: BackgroundStyle) {
        val current = document ?: return
        if (!current.cutoutAvailable) return
        performEdit { doc -> doc.copy(background = style) }
    }

    /**
     * Применяет результат ИИ. Ожидаемый документ нужен, чтобы не применить
     * устаревший результат, если документ успел измениться.
     */
    fun applyAiCutout(expected: EditorDocument, outcome: AiCutoutOutcome): Boolean {
        val current = document ?: return false
        if (current !== expected) return false

        performEdit { doc ->
            doc.copy(
                base = outcome.full,
                previewBase = outcome.preview,
                adjustments = Adjustments(),
                presetId = Presets.ORIGINAL_ID,
                background = BackgroundStyle.Transparent,
                cutoutModel = outcome.modelLabel,
                cropRatioId = doc.cropRatioId,
            )
        }
        return true
    }

    // ---------------------------------------------------------------------
    // Геометрия
    // ---------------------------------------------------------------------

    fun rotateClockwise() {
        val current = document ?: return
        val rotated = ImageTransforms.rotateClockwise(current.base.image)
        val ratioAfter = if (current.cropRatioId == "1:1") "1:1" else null
        applyGeometry(rotated, ratioAfter)
    }

    fun rotateCounterClockwise() {
        val current = document ?: return
        val rotated = ImageTransforms.rotateCounterClockwise(current.base.image)
        val ratioAfter = if (current.cropRatioId == "1:1") "1:1" else null
        applyGeometry(rotated, ratioAfter)
    }

    fun flipHorizontal() {
        val current = document ?: return
        applyGeometry(ImageTransforms.flipHorizontal(current.base.image), current.cropRatioId)
    }

    fun flipVertical() {
        val current = document ?: return
        applyGeometry(ImageTransforms.flipVertical(current.base.image), current.cropRatioId)
    }

    /**
     * Кадрирует по центру под выбранное соотношение сторон.
     * @return true, если кадрирование было применено.
     */
    fun cropToRatio(ratio: CropRatio): Boolean {
        val current = document ?: return false
        val cropped = ImageTransforms.cropToAspectRatio(current.base.image, ratio.value) ?: return false
        applyGeometry(cropped, ratio.id)
        return true
    }

    private fun applyGeometry(newBase: Bitmap, cropRatioId: String?) {
        performEdit { doc ->
            doc.copy(
                base = LoadedImage(newBase),
                previewBase = LoadedImage(ImageFiles.makePreview(newBase)),
                cropRatioId = cropRatioId,
            )
        }
    }

    companion object {
        private const val MAX_HISTORY = 8
    }
}
