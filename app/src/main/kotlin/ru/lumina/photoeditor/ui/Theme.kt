package ru.lumina.photoeditor.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

object LuminaColors {
    val Bg = Color(0xFF0B0E13)
    val Panel = Color(0xFF12171F)
    val PanelRaised = Color(0xFF19212C)
    val PanelHigh = Color(0xFF222D3C)
    val Border = Color(0xFF2B3647)
    val BorderSoft = Color(0xFF1F2835)

    val Accent = Color(0xFFFFB454)
    val AccentDeep = Color(0xFFFF8748)
    val AccentText = Color(0xFF1B1206)

    val Text = Color(0xFFF4F1EC)
    val TextMuted = Color(0xFF95A2B5)
    val TextDim = Color(0xFF687589)

    val Success = Color(0xFF63D6A2)
    val Danger = Color(0xFFFF7B7B)

    val CanvasTop = Color(0xFF11161F)
    val CanvasBottom = Color(0xFF080B10)
    val Scrim = Color(0xB805070A)
}

val AccentBrush: Brush = Brush.linearGradient(
    colors = listOf(LuminaColors.Accent, LuminaColors.AccentDeep),
)

private val LuminaColorScheme = darkColorScheme(
    primary = LuminaColors.Accent,
    onPrimary = LuminaColors.AccentText,
    secondary = LuminaColors.AccentDeep,
    onSecondary = LuminaColors.AccentText,
    background = LuminaColors.Bg,
    onBackground = LuminaColors.Text,
    surface = LuminaColors.Panel,
    onSurface = LuminaColors.Text,
    surfaceVariant = LuminaColors.PanelRaised,
    onSurfaceVariant = LuminaColors.TextMuted,
    outline = LuminaColors.Border,
    error = LuminaColors.Danger,
    onError = Color(0xFF2A0B0B),
)

@Composable
fun LuminaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LuminaColorScheme,
        content = content,
    )
}
