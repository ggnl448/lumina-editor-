package ru.lumina.photoeditor.model

/**
 * Фон, который подкладывается под вырезанный ИИ объект.
 * Цвета хранятся как непрозрачные ARGB.
 */
sealed interface BackgroundStyle {
    data object Transparent : BackgroundStyle
    data class Solid(val argb: Int) : BackgroundStyle
    data class VerticalGradient(val topArgb: Int, val bottomArgb: Int) : BackgroundStyle
}

data class BackgroundOption(
    val id: String,
    val title: String,
    val style: BackgroundStyle,
)

object BackgroundOptions {
    private fun solid(id: String, title: String, argb: Long): BackgroundOption =
        BackgroundOption(id, title, BackgroundStyle.Solid(argb.toInt()))

    private fun gradient(id: String, title: String, top: Long, bottom: Long): BackgroundOption =
        BackgroundOption(id, title, BackgroundStyle.VerticalGradient(top.toInt(), bottom.toInt()))

    val transparent = BackgroundOption("transparent", "Прозрачный", BackgroundStyle.Transparent)

    val all: List<BackgroundOption> = listOf(
        transparent,
        solid("white", "Белый", 0xFFFFFFFF),
        solid("black", "Чёрный", 0xFF0B0D10),
        solid("graphite", "Графит", 0xFF2B303A),
        solid("studio", "Студия", 0xFFE7E2DA),
        solid("cream", "Крем", 0xFFF6EEDF),
        solid("mint", "Мята", 0xFFD9F2E6),
        solid("sky", "Небо", 0xFFDCE9F7),
        solid("blush", "Румянец", 0xFFF7DFE3),
        gradient("sunset", "Закат", 0xFFFF8A5B, 0xFFFFD08A),
        gradient("ocean", "Океан", 0xFF2E7DD1, 0xFF0B2A5B),
        gradient("lilac", "Сирень", 0xFFC9B6F7, 0xFF6D4AC4),
    )
}

data class CropRatio(
    val id: String,
    val label: String,
    val value: Double,
)

object CropRatios {
    val all: List<CropRatio> = listOf(
        CropRatio("1:1", "1:1", 1.0),
        CropRatio("4:5", "4:5", 4.0 / 5.0),
        CropRatio("3:4", "3:4", 3.0 / 4.0),
        CropRatio("2:3", "2:3", 2.0 / 3.0),
        CropRatio("3:2", "3:2", 3.0 / 2.0),
        CropRatio("4:3", "4:3", 4.0 / 3.0),
        CropRatio("16:9", "16:9", 16.0 / 9.0),
        CropRatio("9:16", "9:16", 9.0 / 16.0),
    )
}

enum class ExportFormat(
    val label: String,
    val extension: String,
    val description: String,
) {
    PNG("PNG", "png", "Без потерь · поддерживает прозрачность"),
    JPEG("JPEG", "jpg", "Компактный файл · качество настраивается"),
}
