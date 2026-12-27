package ru.lumina.photoeditor.ui

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.lumina.photoeditor.model.EditorDocument
import ru.lumina.photoeditor.model.ExportFormat
import kotlin.math.roundToInt

/** Диалог ошибки в стиле Lumina. */
@Composable
fun ErrorDialog(info: ErrorInfo, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.widthIn(min = 280.dp, max = 520.dp),
        icon = {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(LuminaColors.Danger.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Warning,
                    contentDescription = null,
                    tint = LuminaColors.Danger,
                    modifier = Modifier.size(24.dp),
                )
            }
        },
        title = {
            Text(
                text = info.title,
                color = LuminaColors.Text,
                fontSize = 19.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = info.message,
                    color = LuminaColors.TextMuted,
                    fontSize = 13.sp,
                    lineHeight = 20.sp,
                )
                val hint = info.hint
                if (!hint.isNullOrBlank()) {
                    Spacer(Modifier.height(14.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(LuminaColors.Panel)
                            .border(1.dp, LuminaColors.BorderSoft, RoundedCornerShape(12.dp))
                            .padding(12.dp),
                    ) {
                        Text(
                            text = "Как исправить",
                            color = LuminaColors.Accent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = hint,
                            color = LuminaColors.TextMuted,
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                        )
                    }
                }
            }
        },
        confirmButton = {
            LuminaPrimaryButton(
                text = "Понятно",
                onClick = onDismiss,
                height = 42.dp,
            )
        },
        shape = RoundedCornerShape(22.dp),
        containerColor = LuminaColors.PanelRaised,
        titleContentColor = LuminaColors.Text,
        textContentColor = LuminaColors.TextMuted,
        iconContentColor = LuminaColors.Danger,
    )
}

/**
 * Модальная карточка экспорта. Рисуется поверх всего окна:
 * затемняющая подложка и центрированная карточка — соседи в Box.
 */
@Composable
fun ExportOverlay(
    document: EditorDocument,
    onDismiss: () -> Unit,
    onConfirm: (format: ExportFormat, quality: Int) -> Unit,
) {
    var format by remember { mutableStateOf(ExportFormat.PNG) }
    var quality by remember { mutableStateOf(92f) }

    val shape = RoundedCornerShape(24.dp)
    val scrimInteraction = remember { MutableInteractionSource() }
    val cardInteraction = remember { MutableInteractionSource() }

    Box(modifier = Modifier.fillMaxSize()) {
        // Подложка: закрывает окно по клику и перехватывает все события касаний.
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(LuminaColors.Scrim)
                .clickable(
                    interactionSource = scrimInteraction,
                    indication = null,
                    onClick = onDismiss,
                ),
        )

        // Карточка экспорта.
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .widthIn(min = 280.dp, max = 540.dp)
                .fillMaxWidth(0.92f)
                .clip(shape)
                .background(LuminaColors.PanelRaised)
                .border(1.dp, LuminaColors.Border, shape)
                .clickable(
                    interactionSource = cardInteraction,
                    indication = null,
                    onClick = {},
                )
                .padding(22.dp),
        ) {
            // Заголовок
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Экспорт изображения",
                        color = LuminaColors.Text,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "${document.displayName} · ${document.width} × ${document.height} px",
                        color = LuminaColors.TextMuted,
                        fontSize = 12.sp,
                        maxLines = 1,
                    )
                }
                Spacer(Modifier.width(12.dp))
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(LuminaColors.PanelHigh),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Закрыть",
                            tint = LuminaColors.TextMuted,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            Spacer(Modifier.height(22.dp))
            SectionHeader(title = "Формат файла")
            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                FormatOptionCard(
                    format = ExportFormat.PNG,
                    selected = format == ExportFormat.PNG,
                    onClick = { format = ExportFormat.PNG },
                    modifier = Modifier.weight(1f),
                )
                FormatOptionCard(
                    format = ExportFormat.JPEG,
                    selected = format == ExportFormat.JPEG,
                    onClick = { format = ExportFormat.JPEG },
                    modifier = Modifier.weight(1f),
                )
            }

            if (format == ExportFormat.JPEG) {
                Spacer(Modifier.height(18.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Качество JPEG",
                        color = LuminaColors.Text,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    PillBadge(
                        text = "${quality.roundToInt()}%",
                        background = LuminaColors.Accent.copy(alpha = 0.16f),
                        contentColor = LuminaColors.Accent,
                    )
                }
                Slider(
                    value = quality,
                    onValueChange = { quality = it.roundToInt().toFloat() },
                    valueRange = 60f..100f,
                    modifier = Modifier.fillMaxWidth(),
                    colors = luminaSliderColors(),
                )
                Text(
                    text = "60% — компактный файл · 100% — максимальная детализация",
                    color = LuminaColors.TextDim,
                    fontSize = 11.sp,
                )
            }

            Spacer(Modifier.height(18.dp))

            // Пояснение о прозрачности и подложке
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(LuminaColors.Panel)
                    .border(1.dp, LuminaColors.BorderSoft, RoundedCornerShape(14.dp))
                    .padding(14.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Icon(
                    imageVector = Icons.Filled.Info,
                    contentDescription = null,
                    tint = LuminaColors.Accent,
                    modifier = Modifier
                        .padding(top = 1.dp)
                        .size(18.dp),
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = when (format) {
                        ExportFormat.PNG ->
                            "PNG сохраняет прозрачность и детали без потерь. Если после удаления фона выбрана подложка, она попадёт в готовый файл."
                        ExportFormat.JPEG ->
                            "JPEG не поддерживает прозрачность: участки без фона будут залиты белым. Выбранная подложка сохранится, а качество сжатия можно настроить выше."
                    },
                    color = LuminaColors.TextMuted,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                )
            }

            Spacer(Modifier.height(22.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LuminaSecondaryButton(
                    text = "Отмена",
                    onClick = onDismiss,
                    height = 42.dp,
                )
                Spacer(Modifier.width(10.dp))
                LuminaPrimaryButton(
                    text = "Сохранить файл…",
                    onClick = { onConfirm(format, quality.roundToInt()) },
                    icon = Icons.Filled.Save,
                    height = 44.dp,
                )
            }
        }
    }
}

@Composable
private fun FormatOptionCard(
    format: ExportFormat,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(if (selected) LuminaColors.PanelHigh else LuminaColors.Panel)
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) LuminaColors.Accent else LuminaColors.BorderSoft,
                shape = shape,
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            )
            .padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SelectionDot(selected = selected)
            Spacer(Modifier.width(9.dp))
            Text(
                text = format.label,
                color = if (selected) LuminaColors.Text else LuminaColors.TextMuted,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = if (format == ExportFormat.PNG) "Без потерь" else "Компактный",
                color = if (selected) LuminaColors.Accent else LuminaColors.TextDim,
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
            )
        }
        Spacer(Modifier.height(9.dp))
        Text(
            text = format.description,
            color = LuminaColors.TextMuted,
            fontSize = 11.sp,
            lineHeight = 16.sp,
        )
    }
}

@Composable
internal fun SelectionDot(selected: Boolean, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(18.dp)
            .clip(CircleShape)
            .background(if (selected) LuminaColors.Accent else Color.Transparent)
            .border(
                width = 1.5.dp,
                color = if (selected) LuminaColors.Accent else LuminaColors.Border,
                shape = CircleShape,
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(LuminaColors.AccentText),
            )
        }
    }
}

@Composable
internal fun luminaSliderColors() = SliderDefaults.colors(
    thumbColor = LuminaColors.Accent,
    activeTrackColor = LuminaColors.Accent,
    inactiveTrackColor = LuminaColors.PanelHigh,
    disabledThumbColor = LuminaColors.TextDim,
    disabledActiveTrackColor = LuminaColors.Border,
    disabledInactiveTrackColor = LuminaColors.PanelHigh,
)

/**
 * Полноэкранная блокирующая плашка с прогрессом:
 * используется при открытии файла и сохранении результата.
 */
@Composable
fun BlockingOverlay(
    title: String,
    subtitle: String?,
    note: String?,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xC705070A))
            .clickable(interactionSource = interaction, indication = null, onClick = {}),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(min = 280.dp, max = 480.dp)
                .fillMaxWidth(0.86f)
                .clip(RoundedCornerShape(24.dp))
                .background(LuminaColors.PanelRaised)
                .border(1.dp, LuminaColors.Border, RoundedCornerShape(24.dp))
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(42.dp),
                color = LuminaColors.Accent,
                strokeWidth = 3.5.dp,
                trackColor = LuminaColors.PanelHigh,
            )
            Spacer(Modifier.height(18.dp))
            Text(
                text = title,
                color = LuminaColors.Text,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = subtitle,
                    color = LuminaColors.TextMuted,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    textAlign = TextAlign.Center,
                )
            }
            if (!note.isNullOrBlank()) {
                Spacer(Modifier.height(18.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(LuminaColors.Panel)
                        .border(1.dp, LuminaColors.BorderSoft, RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    verticalAlignment = Alignment.Top,
                ) {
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
                        text = note,
                        color = LuminaColors.TextMuted,
                        fontSize = 11.sp,
                        lineHeight = 16.sp,
                    )
                }
            }
        }
    }
}
