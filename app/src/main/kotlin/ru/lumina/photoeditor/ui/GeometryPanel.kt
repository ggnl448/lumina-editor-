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
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.RotateLeft
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.lumina.photoeditor.model.CropRatio
import ru.lumina.photoeditor.model.CropRatios
import ru.lumina.photoeditor.model.EditorDocument
import java.util.Locale

@Composable
fun GeometryPanel(
    document: EditorDocument,
    enabled: Boolean,
    onRotateClockwise: () -> Unit,
    onRotateCounterClockwise: () -> Unit,
    onFlipHorizontal: () -> Unit,
    onFlipVertical: () -> Unit,
    onCrop: (CropRatio) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            text = "Поворот, отражение и кадрирование применяются к самому изображению. " +
                "Любой шаг можно отменить кнопкой «Отменить».",
            color = LuminaColors.TextMuted,
            fontSize = 12.sp,
            lineHeight = 18.sp,
        )

        // ---------------------------------------------------------------
        // Поворот и отражение
        // ---------------------------------------------------------------
        PanelCard(padding = 16.dp) {
            SectionHeader(title = "Трансформации")
            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                TransformTile(
                    label = "Влево",
                    description = "Повернуть против часовой стрелки",
                    icon = Icons.Filled.RotateLeft,
                    enabled = enabled,
                    onClick = onRotateCounterClockwise,
                    modifier = Modifier.weight(1f),
                )
                TransformTile(
                    label = "Вправо",
                    description = "Повернуть по часовой стрелке",
                    icon = Icons.Filled.RotateRight,
                    enabled = enabled,
                    onClick = onRotateClockwise,
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                TransformTile(
                    label = "По горизонтали",
                    description = "Отразить зеркально слева направо",
                    icon = Icons.Filled.Flip,
                    enabled = enabled,
                    onClick = onFlipHorizontal,
                    modifier = Modifier.weight(1f),
                )
                TransformTile(
                    label = "По вертикали",
                    description = "Отразить зеркально сверху вниз",
                    icon = Icons.Filled.Flip,
                    iconRotation = 90f,
                    enabled = enabled,
                    onClick = onFlipVertical,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // ---------------------------------------------------------------
        // Кадрирование по пропорциям
        // ---------------------------------------------------------------
        PanelCard(padding = 16.dp) {
            SectionHeader(title = "Кадрирование по центру")
            Spacer(Modifier.height(10.dp))

            CropRatios.all.chunked(2).forEachIndexed { rowIndex, rowRatios ->
                if (rowIndex > 0) Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    rowRatios.forEach { ratio ->
                        RatioChip(
                            ratio = ratio,
                            selected = document.cropRatioId == ratio.id,
                            enabled = enabled,
                            onClick = { onCrop(ratio) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            Text(
                text = "Пропорции применяются по центру изображения: лишние пиксели по краям " +
                    "отбрасываются без растяжения. Чтобы вернуть исходный кадр, нажмите «Отменить».",
                color = LuminaColors.TextMuted,
                fontSize = 11.sp,
                lineHeight = 16.sp,
            )
        }

        // ---------------------------------------------------------------
        // Информация о размере
        // ---------------------------------------------------------------
        val aspect = document.width.toFloat() / document.height.coerceAtLeast(1).toFloat()
        val megapixels = document.width.toDouble() * document.height.toDouble() / 1_000_000.0
        val sizeSummary = String.format(
            Locale.US,
            "%.1f Мп · соотношение сторон %.2f : 1",
            megapixels,
            aspect,
        )
        val sourceNote = if (document.width == document.original.width && document.height == document.original.height) {
            "Совпадает с исходником ${document.original.width} × ${document.original.height} px."
        } else {
            "Исходник: ${document.original.width} × ${document.original.height} px."
        }

        PanelCard(padding = 16.dp) {
            SectionHeader(title = "Текущий размер")
            Spacer(Modifier.height(10.dp))
            Text(
                text = "${document.width} × ${document.height} px",
                color = LuminaColors.Text,
                fontSize = 21.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = sizeSummary,
                color = LuminaColors.TextMuted,
                fontSize = 11.sp,
            )
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.Top) {
                Icon(
                    imageVector = Icons.Filled.PhotoLibrary,
                    contentDescription = null,
                    tint = LuminaColors.TextDim,
                    modifier = Modifier
                        .padding(top = 1.dp)
                        .size(15.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "$sourceNote Кадрирование и поворот не растягивают пиксели, " +
                        "поэтому детализация сохраняется.",
                    color = LuminaColors.TextMuted,
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                )
            }
        }
    }
}

@Composable
private fun TransformTile(
    label: String,
    description: String,
    icon: ImageVector,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconRotation: Float = 0f,
) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = modifier
            .height(64.dp)
            .clip(shape)
            .background(LuminaColors.Panel)
            .border(1.dp, LuminaColors.BorderSoft, shape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = enabled,
                onClick = onClick,
            )
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(LuminaColors.PanelHigh),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = description,
                tint = if (enabled) LuminaColors.Accent else LuminaColors.TextDim,
                modifier = Modifier
                    .size(18.dp)
                    .rotate(iconRotation),
            )
        }
        Spacer(Modifier.width(7.dp))
        Text(
            text = label,
            color = if (enabled) LuminaColors.Text else LuminaColors.TextDim,
            fontSize = 12.sp,
            lineHeight = 15.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Start,
            maxLines = 2,
        )
    }
}

@Composable
private fun RatioChip(
    ratio: CropRatio,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = modifier
            .height(42.dp)
            .clip(shape)
            .background(if (selected) LuminaColors.Accent.copy(alpha = 0.14f) else LuminaColors.Panel)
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
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = ratio.label,
            color = when {
                selected -> LuminaColors.Accent
                enabled -> LuminaColors.Text
                else -> LuminaColors.TextDim
            },
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
        )
    }
}
