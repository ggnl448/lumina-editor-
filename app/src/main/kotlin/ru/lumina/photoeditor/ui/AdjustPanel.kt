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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.lumina.photoeditor.model.AdjustmentGroup
import ru.lumina.photoeditor.model.AdjustmentKey
import ru.lumina.photoeditor.model.Adjustments
import ru.lumina.photoeditor.model.EditorDocument
import ru.lumina.photoeditor.model.formatAdjustmentValue
import kotlin.math.roundToInt

@Composable
fun AdjustPanel(
    document: EditorDocument,
    enabled: Boolean,
    onPreviewAdjustments: (Adjustments) -> Unit,
    onCommitPreview: () -> Unit,
    onResetAdjustments: () -> Unit,
    onResetAll: () -> Unit,
) {
    val adjustments = document.adjustments

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Заголовок секции с быстрым сбросом только коррекции
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (adjustments.isNeutral) "Значения по умолчанию" else "Коррекция применена",
                    color = if (adjustments.isNeutral) LuminaColors.TextMuted else LuminaColors.Text,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = if (adjustments.isNeutral) "Двигайте ползунки — превью обновится сразу"
                    else "Любое изменение можно отменить кнопкой «Отменить»",
                    color = LuminaColors.TextDim,
                    fontSize = 11.sp,
                )
            }
            Spacer(Modifier.width(10.dp))
            PanelTextChip(
                text = "Сбросить",
                enabled = enabled && !adjustments.isNeutral,
                onClick = onResetAdjustments,
            )
        }

        AdjustmentGroup.entries.forEach { group ->
            PanelCard(padding = 16.dp) {
                SectionHeader(title = group.title)
                Spacer(Modifier.height(12.dp))

                val keys = AdjustmentKey.entries.filter { it.group == group }
                keys.forEachIndexed { index, key ->
                    if (index > 0) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 10.dp)
                                .height(1.dp)
                                .background(LuminaColors.BorderSoft),
                        )
                    }
                    AdjustmentSliderRow(
                        key = key,
                        value = adjustments[key],
                        enabled = enabled,
                        onChange = { newValue ->
                            onPreviewAdjustments(adjustments.with(key, newValue))
                        },
                        onCommit = onCommitPreview,
                    )
                }
            }
        }

        // Сброс вообще всех правок (не только ползунков)
        PanelCard(padding = 16.dp) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(LuminaColors.Danger.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Restore,
                        contentDescription = null,
                        tint = LuminaColors.Danger,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Начать заново",
                        color = LuminaColors.Text,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Уберёт коррекцию, вырезание, фон и кадрирование. Исходное фото сохранится.",
                        color = LuminaColors.TextMuted,
                        fontSize = 11.sp,
                        lineHeight = 16.sp,
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            LuminaSecondaryButton(
                text = "Сбросить всё к оригиналу",
                onClick = onResetAll,
                enabled = enabled && document.isModified,
                modifier = Modifier.fillMaxWidth(),
                icon = Icons.Filled.Restore,
                height = 42.dp,
            )
        }
    }
}

@Composable
private fun AdjustmentSliderRow(
    key: AdjustmentKey,
    value: Float,
    enabled: Boolean,
    onChange: (Float) -> Unit,
    onCommit: () -> Unit,
) {
    val active = value != 0f
    val minInt = key.min.roundToInt()
    val maxInt = key.max.roundToInt()
    val displayValue = if (key.min < 0f) {
        formatAdjustmentValue(value)
    } else {
        value.roundToInt().toString()
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = key.label,
                color = if (active) LuminaColors.Text else LuminaColors.TextMuted,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
            )
            PillBadge(
                text = displayValue,
                background = if (active) LuminaColors.Accent.copy(alpha = 0.15f) else LuminaColors.PanelHigh,
                contentColor = if (active) LuminaColors.Accent else LuminaColors.TextMuted,
            )
        }
        Slider(
            value = value.coerceIn(key.min, key.max),
            onValueChange = { raw ->
                val snapped = raw.roundToInt().coerceIn(minInt, maxInt).toFloat()
                if (snapped != value) onChange(snapped)
            },
            valueRange = key.min..key.max,
            onValueChangeFinished = onCommit,
            enabled = enabled,
            colors = luminaSliderColors(),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun PanelTextChip(
    text: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(50)
    Box(
        modifier = Modifier
            .clip(shape)
            .background(if (enabled) LuminaColors.PanelRaised else LuminaColors.Panel)
            .border(
                width = 1.dp,
                color = if (enabled) LuminaColors.Border else LuminaColors.BorderSoft,
                shape = shape,
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = enabled,
                onClick = onClick,
            )
            .padding(horizontal = 12.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = if (enabled) LuminaColors.Text else LuminaColors.TextDim.copy(alpha = 0.55f),
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
        )
    }
}
