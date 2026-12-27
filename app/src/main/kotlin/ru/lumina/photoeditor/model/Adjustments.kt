package ru.lumina.photoeditor.model

import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Все цветовые и тональные настройки изображения.
 * Значения хранятся в «человеческих» единицах: от -100 до +100
 * (кроме fade и vignette — от 0 до 100).
 */
data class Adjustments(
    val exposure: Float = 0f,
    val contrast: Float = 0f,
    val highlights: Float = 0f,
    val shadows: Float = 0f,
    val saturation: Float = 0f,
    val warmth: Float = 0f,
    val tint: Float = 0f,
    val fade: Float = 0f,
    val vignette: Float = 0f,
) {
    val isNeutral: Boolean
        get() = abs(exposure) < 0.001f &&
            abs(contrast) < 0.001f &&
            abs(highlights) < 0.001f &&
            abs(shadows) < 0.001f &&
            abs(saturation) < 0.001f &&
            abs(warmth) < 0.001f &&
            abs(tint) < 0.001f &&
            abs(fade) < 0.001f &&
            abs(vignette) < 0.001f

    operator fun get(key: AdjustmentKey): Float = when (key) {
        AdjustmentKey.EXPOSURE -> exposure
        AdjustmentKey.CONTRAST -> contrast
        AdjustmentKey.HIGHLIGHTS -> highlights
        AdjustmentKey.SHADOWS -> shadows
        AdjustmentKey.SATURATION -> saturation
        AdjustmentKey.WARMTH -> warmth
        AdjustmentKey.TINT -> tint
        AdjustmentKey.FADE -> fade
        AdjustmentKey.VIGNETTE -> vignette
    }

    fun with(key: AdjustmentKey, value: Float): Adjustments {
        val safeValue = value.coerceIn(key.min, key.max)
        return when (key) {
            AdjustmentKey.EXPOSURE -> copy(exposure = safeValue)
            AdjustmentKey.CONTRAST -> copy(contrast = safeValue)
            AdjustmentKey.HIGHLIGHTS -> copy(highlights = safeValue)
            AdjustmentKey.SHADOWS -> copy(shadows = safeValue)
            AdjustmentKey.SATURATION -> copy(saturation = safeValue)
            AdjustmentKey.WARMTH -> copy(warmth = safeValue)
            AdjustmentKey.TINT -> copy(tint = safeValue)
            AdjustmentKey.FADE -> copy(fade = safeValue)
            AdjustmentKey.VIGNETTE -> copy(vignette = safeValue)
        }
    }
}

enum class AdjustmentGroup(val title: String) {
    LIGHT("Свет"),
    COLOR("Цвет"),
    EFFECTS("Эффекты"),
}

enum class AdjustmentKey(
    val label: String,
    val min: Float,
    val max: Float,
    val group: AdjustmentGroup,
) {
    EXPOSURE("Экспозиция", -100f, 100f, AdjustmentGroup.LIGHT),
    CONTRAST("Контраст", -100f, 100f, AdjustmentGroup.LIGHT),
    HIGHLIGHTS("Светлые участки", -100f, 100f, AdjustmentGroup.LIGHT),
    SHADOWS("Тени", -100f, 100f, AdjustmentGroup.LIGHT),
    SATURATION("Насыщенность", -100f, 100f, AdjustmentGroup.COLOR),
    WARMTH("Температура", -100f, 100f, AdjustmentGroup.COLOR),
    TINT("Оттенок", -100f, 100f, AdjustmentGroup.COLOR),
    FADE("Матовость", 0f, 100f, AdjustmentGroup.EFFECTS),
    VIGNETTE("Виньетка", 0f, 100f, AdjustmentGroup.EFFECTS),
}

/** Форматирует значение слайдера: +12, -7, 0. */
fun formatAdjustmentValue(value: Float): String {
    val rounded = value.roundToInt()
    return when {
        rounded > 0 -> "+$rounded"
        else -> rounded.toString()
    }
}

data class FilterPreset(
    val id: String,
    val name: String,
    val description: String,
    val adjustments: Adjustments,
)

object Presets {
    const val ORIGINAL_ID = "original"

    val original = FilterPreset(
        id = ORIGINAL_ID,
        name = "Оригинал",
        description = "Без цветовых изменений",
        adjustments = Adjustments(),
    )

    val all: List<FilterPreset> = listOf(
        original,
        FilterPreset(
            id = "vivid",
            name = "Яркий",
            description = "Сочные цвета и чистый контраст",
            adjustments = Adjustments(exposure = 6f, contrast = 14f, shadows = -4f, saturation = 22f),
        ),
        FilterPreset(
            id = "warm",
            name = "Тёплый",
            description = "Золотистые оттенки и мягкий свет",
            adjustments = Adjustments(exposure = 4f, contrast = 6f, saturation = 8f, warmth = 24f, tint = 4f),
        ),
        FilterPreset(
            id = "cool",
            name = "Холодный",
            description = "Свежий воздух и синие тени",
            adjustments = Adjustments(exposure = 2f, contrast = 10f, saturation = 4f, warmth = -24f, tint = -4f),
        ),
        FilterPreset(
            id = "mono",
            name = "Чёрно-белый",
            description = "Классический монохром с глубиной",
            adjustments = Adjustments(contrast = 16f, highlights = 8f, shadows = -8f, saturation = -100f, vignette = 12f),
        ),
        FilterPreset(
            id = "film",
            name = "Плёнка",
            description = "Приглушённые цвета и мягкая дымка",
            adjustments = Adjustments(contrast = -8f, saturation = -14f, warmth = 10f, fade = 34f, vignette = 20f),
        ),
        FilterPreset(
            id = "drama",
            name = "Драма",
            description = "Глубокие тени и выразительный контраст",
            adjustments = Adjustments(contrast = 28f, highlights = -12f, shadows = -22f, saturation = -12f, vignette = 34f),
        ),
        FilterPreset(
            id = "portrait",
            name = "Портрет",
            description = "Мягкая кожа и тёплый свет",
            adjustments = Adjustments(
                exposure = 5f,
                contrast = -4f,
                highlights = -6f,
                shadows = 16f,
                saturation = -6f,
                warmth = 10f,
                fade = 8f,
            ),
        ),
        FilterPreset(
            id = "dream",
            name = "Мечта",
            description = "Пастельные тона и лёгкое свечение",
            adjustments = Adjustments(
                exposure = 3f,
                contrast = -12f,
                shadows = 14f,
                saturation = -8f,
                warmth = 6f,
                fade = 46f,
                vignette = 8f,
            ),
        ),
    )

    fun byId(id: String?): FilterPreset = all.firstOrNull { it.id == id } ?: original
}
