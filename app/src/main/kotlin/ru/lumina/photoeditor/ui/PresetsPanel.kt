package ru.lumina.photoeditor.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.lumina.photoeditor.model.FilterPreset
import ru.lumina.photoeditor.model.Presets

@Composable
fun PresetsPanel(
    currentPresetId: String?,
    enabled: Boolean,
    onApplyPreset: (FilterPreset) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            text = "Готовые цветовые стили. Выберите подходящий — его всегда можно донастроить " +
                "ползунками на вкладке «Правка».",
            color = LuminaColors.TextMuted,
            fontSize = 12.sp,
            lineHeight = 18.sp,
        )

        Presets.all.chunked(2).forEach { rowPresets ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                rowPresets.forEach { preset ->
                    PresetCard(
                        preset = preset,
                        selected = currentPresetId == preset.id,
                        enabled = enabled,
                        onClick = { onApplyPreset(preset) },
                        modifier = Modifier.weight(1f),
                    )
                }
                if (rowPresets.size == 1) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }

        PanelCard(padding = 14.dp) {
            Row(verticalAlignment = Alignment.Top) {
                Icon(
                    imageVector = Icons.Filled.Info,
                    contentDescription = null,
                    tint = LuminaColors.TextDim,
                    modifier = Modifier
                        .padding(top = 1.dp)
                        .size(15.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Пресет заменяет текущую цветовую коррекцию. Если после него подвигать " +
                        "ползунки, подсветка пресета снимется, а значения останутся вашими.",
                    color = LuminaColors.TextMuted,
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                )
            }
        }
    }
}

@Composable
private fun PresetCard(
    preset: FilterPreset,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(16.dp)
    val colors = presetSwatchColors(preset.id)

    Column(
        modifier = modifier
            .height(168.dp)
            .clip(shape)
            .background(if (selected) LuminaColors.Accent.copy(alpha = 0.10f) else LuminaColors.PanelRaised)
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) LuminaColors.Accent else LuminaColors.BorderSoft,
                shape = shape,
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = enabled,
                onClick = onClick,
            )
            .padding(10.dp),
    ) {
        // Градиентный образец стиля
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(70.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(Brush.linearGradient(colors = colors)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.16f)),
                        ),
                    ),
            )
            if (selected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(7.dp)
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(LuminaColors.Accent),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = "Выбран",
                        tint = LuminaColors.AccentText,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
        }

        Spacer(Modifier.height(9.dp))
        Text(
            text = preset.name,
            color = if (selected) LuminaColors.Text else LuminaColors.Text.copy(alpha = 0.92f),
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = preset.description,
            color = LuminaColors.TextMuted,
            fontSize = 11.sp,
            lineHeight = 15.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private fun presetSwatchColors(id: String): List<Color> = when (id) {
    "vivid" -> listOf(Color(0xFFFF3D77), Color(0xFFFF9F1C), Color(0xFFFFE45E))
    "warm" -> listOf(Color(0xFF5E2F1B), Color(0xFFDD8138), Color(0xFFF8D9A5))
    "cool" -> listOf(Color(0xFF10325C), Color(0xFF3A86C8), Color(0xFFB9E2F5))
    "mono" -> listOf(Color(0xFF171A1F), Color(0xFF7A7F87), Color(0xFFEDEFF2))
    "film" -> listOf(Color(0xFF473A30), Color(0xFFB1865C), Color(0xFFEAD9B8))
    "drama" -> listOf(Color(0xFF0C0F14), Color(0xFF3B2E3D), Color(0xFF9A4E3D))
    "portrait" -> listOf(Color(0xFF70423E), Color(0xFFD89880), Color(0xFFF7DFCA))
    "dream" -> listOf(Color(0xFF7464A6), Color(0xFFE1A4C6), Color(0xFFFFE8C9))
    else -> listOf(Color(0xFF34404F), Color(0xFF8594AA), Color(0xFFE3E8EF))
}
