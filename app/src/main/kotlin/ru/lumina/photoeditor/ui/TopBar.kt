package ru.lumina.photoeditor.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.lumina.photoeditor.model.EditorDocument

@Composable
fun TopBar(
    document: EditorDocument?,
    canUndo: Boolean,
    canRedo: Boolean,
    enabled: Boolean,
    compact: Boolean,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onOpen: () -> Unit,
    onExport: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(LuminaColors.Panel)
            .statusBarsPadding()
            .height(if (compact) 60.dp else 68.dp)
            .drawBehind {
                val stroke = 1.dp.toPx()
                drawLine(
                    color = LuminaColors.BorderSoft,
                    start = Offset(0f, size.height - stroke / 2f),
                    end = Offset(size.width, size.height - stroke / 2f),
                    strokeWidth = stroke,
                )
            },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (compact) 60.dp else 68.dp)
                .padding(horizontal = if (compact) 12.dp else 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Логотип
            Box(
                modifier = Modifier
                    .size(if (compact) 34.dp else 38.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(AccentBrush),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.AutoAwesome,
                    contentDescription = "Lumina",
                    tint = LuminaColors.AccentText,
                    modifier = Modifier.size(if (compact) 18.dp else 21.dp),
                )
            }
            Spacer(Modifier.width(if (compact) 9.dp else 11.dp))

            if (compact) {
                Column(modifier = Modifier.weight(1f)) {
                    if (document != null) {
                        Text(
                            text = document.displayName,
                            color = LuminaColors.Text,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "${document.width}×${document.height}",
                                color = LuminaColors.TextMuted,
                                fontSize = 10.sp,
                                maxLines = 1,
                            )
                            if (document.isModified) {
                                Spacer(Modifier.width(6.dp))
                                Box(
                                    modifier = Modifier
                                        .size(5.dp)
                                        .clip(CircleShape)
                                        .background(LuminaColors.Accent),
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "Изменён",
                                    color = LuminaColors.Accent,
                                    fontSize = 10.sp,
                                    maxLines = 1,
                                )
                            }
                        }
                    } else {
                        Text(
                            text = "LUMINA",
                            color = LuminaColors.Text,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 2.6.sp,
                        )
                        Text(
                            text = "AI PHOTO STUDIO",
                            color = LuminaColors.TextDim,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 1.2.sp,
                        )
                    }
                }
            } else {
                Column {
                    Text(
                        text = "LUMINA",
                        color = LuminaColors.Text,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 3.4.sp,
                    )
                    Text(
                        text = "AI PHOTO STUDIO",
                        color = LuminaColors.TextDim,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.3.sp,
                    )
                }

                Spacer(Modifier.width(18.dp))
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(30.dp)
                        .background(LuminaColors.Border),
                )
                Spacer(Modifier.width(18.dp))

                Column(modifier = Modifier.weight(1f)) {
                    if (document != null) {
                        Text(
                            text = document.displayName,
                            color = LuminaColors.Text,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(3.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            val formatLabel = document.displayName
                                .substringAfterLast('.', missingDelimiterValue = "")
                                .uppercase()
                                .take(5)
                                .ifBlank { "IMAGE" }
                            Text(
                                text = "${document.width} × ${document.height} px · $formatLabel",
                                color = LuminaColors.TextMuted,
                                fontSize = 11.sp,
                                maxLines = 1,
                            )
                            Spacer(Modifier.width(9.dp))
                            Box(
                                modifier = Modifier
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (document.isModified) LuminaColors.Accent else LuminaColors.TextDim,
                                    ),
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = if (document.isModified) "Есть изменения" else "Оригинал",
                                color = if (document.isModified) LuminaColors.Accent else LuminaColors.TextDim,
                                fontSize = 11.sp,
                                maxLines = 1,
                            )
                        }
                    } else {
                        Text(
                            text = "Файл не открыт",
                            color = LuminaColors.TextMuted,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = "Откройте фотографию, чтобы начать редактирование",
                            color = LuminaColors.TextDim,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            Spacer(Modifier.width(if (compact) 4.dp else 12.dp))

            TopBarIconButton(
                icon = Icons.AutoMirrored.Filled.Undo,
                contentDescription = "Отменить",
                enabled = enabled && canUndo,
                onClick = onUndo,
                modifier = Modifier.testTag("undo_button"),
            )
            TopBarIconButton(
                icon = Icons.AutoMirrored.Filled.Redo,
                contentDescription = "Повторить",
                enabled = enabled && canRedo,
                onClick = onRedo,
                modifier = Modifier.testTag("redo_button"),
            )

            if (compact) {
                TopBarIconButton(
                    icon = Icons.Filled.FolderOpen,
                    contentDescription = "Открыть",
                    enabled = enabled,
                    onClick = onOpen,
                    modifier = Modifier.testTag("open_button"),
                )
                Spacer(Modifier.width(2.dp))
                TopBarIconButton(
                    icon = Icons.Filled.Save,
                    contentDescription = "Экспорт",
                    enabled = enabled && document != null,
                    accent = enabled && document != null,
                    onClick = onExport,
                    modifier = Modifier.testTag("export_button"),
                )
            } else {
                Spacer(Modifier.width(10.dp))
                LuminaSecondaryButton(
                    text = "Открыть",
                    onClick = onOpen,
                    enabled = enabled,
                    icon = Icons.Filled.FolderOpen,
                    height = 40.dp,
                    modifier = Modifier.testTag("open_button"),
                )
                Spacer(Modifier.width(10.dp))
                LuminaPrimaryButton(
                    text = "Экспорт",
                    onClick = onExport,
                    enabled = enabled && document != null,
                    icon = Icons.Filled.Save,
                    height = 40.dp,
                    modifier = Modifier.testTag("export_button"),
                )
            }
        }
    }
}

@Composable
private fun TopBarIconButton(
    icon: ImageVector,
    contentDescription: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accent: Boolean = false,
) {
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .size(38.dp)
            .clip(shape)
            .background(
                when {
                    accent -> LuminaColors.Accent
                    enabled -> LuminaColors.PanelRaised
                    else -> LuminaColors.Panel
                },
            )
            .border(
                width = 1.dp,
                color = when {
                    accent -> LuminaColors.Accent
                    enabled -> LuminaColors.BorderSoft
                    else -> LuminaColors.BorderSoft.copy(alpha = 0.55f)
                },
                shape = shape,
            )
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = when {
                accent -> LuminaColors.AccentText
                enabled -> LuminaColors.Text
                else -> LuminaColors.TextDim.copy(alpha = 0.45f)
            },
            modifier = Modifier.size(18.dp),
        )
    }
}
