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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.lumina.photoeditor.ai.AiModelId
import ru.lumina.photoeditor.model.BackgroundOption
import ru.lumina.photoeditor.model.BackgroundOptions
import ru.lumina.photoeditor.model.BackgroundStyle
import ru.lumina.photoeditor.model.EditorDocument

@Composable
fun BackgroundPanel(
    document: EditorDocument,
    selectedModel: AiModelId,
    enabled: Boolean,
    aiBusy: AiBusyState?,
    onSelectModel: (AiModelId) -> Unit,
    onRemoveBackground: (AiModelId) -> Unit,
    onSelectBackground: (BackgroundStyle) -> Unit,
) {
    val controlsEnabled = enabled && aiBusy == null
    val cutoutReady = document.cutoutAvailable

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // ---------------------------------------------------------------
        // Карточка удаления фона
        // ---------------------------------------------------------------
        PanelCard(padding = 16.dp) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(AccentBrush),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        tint = LuminaColors.AccentText,
                        modifier = Modifier.size(21.dp),
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Удаление фона",
                        color = LuminaColors.Text,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Локальный сервис или авто-контур",
                        color = LuminaColors.TextMuted,
                        fontSize = 11.sp,
                    )
                }
                if (cutoutReady) {
                    PillBadge(
                        text = "ГОТОВО",
                        background = LuminaColors.Success.copy(alpha = 0.14f),
                        contentColor = LuminaColors.Success,
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            SectionHeader(title = "Модель ИИ")
            Spacer(Modifier.height(8.dp))

            AiModelId.entries.forEachIndexed { index, model ->
                if (index > 0) Spacer(Modifier.height(8.dp))
                ModelOptionRow(
                    model = model,
                    selected = model == selectedModel,
                    enabled = controlsEnabled,
                    onClick = { onSelectModel(model) },
                )
            }

            Spacer(Modifier.height(12.dp))

            val buttonBusy = aiBusy != null
            LuminaPrimaryButton(
                text = when {
                    buttonBusy -> "Обработка…"
                    cutoutReady -> "Удалить фон заново"
                    else -> "Удалить фон"
                },
                onClick = { onRemoveBackground(selectedModel) },
                enabled = controlsEnabled,
                icon = if (cutoutReady && !buttonBusy) Icons.Filled.Refresh else Icons.Filled.AutoAwesome,
                modifier = Modifier.fillMaxWidth(),
                height = 46.dp,
            )

            Spacer(Modifier.height(10.dp))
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
                    text = "Если запущен локальный сервис Lumina AI (127.0.0.1:3927), используется " +
                        "нейросеть. Иначе фон удаляется прямо на устройстве по контуру и цвету.",
                    color = LuminaColors.TextMuted,
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                )
            }

            if (cutoutReady && aiBusy == null) {
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(LuminaColors.Success.copy(alpha = 0.09f))
                        .border(
                            width = 1.dp,
                            color = LuminaColors.Success.copy(alpha = 0.28f),
                            shape = RoundedCornerShape(12.dp),
                        )
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = null,
                        tint = LuminaColors.Success,
                        modifier = Modifier.size(17.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Фон удалён",
                            color = LuminaColors.Text,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(Modifier.height(1.dp))
                        Text(
                            text = "Модель: ${document.cutoutModel.orEmpty()} · детали сохранены в полном разрешении",
                            color = LuminaColors.TextMuted,
                            fontSize = 10.sp,
                            lineHeight = 14.sp,
                        )
                    }
                }
            }
        }

        // ---------------------------------------------------------------
        // Карточка выбора подложки
        // ---------------------------------------------------------------
        PanelCard(padding = 16.dp) {
            SectionHeader(title = "Фон под объектом")
            Spacer(Modifier.height(10.dp))

            if (!cutoutReady) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(LuminaColors.Panel)
                        .border(1.dp, LuminaColors.BorderSoft, RoundedCornerShape(12.dp))
                        .padding(11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = null,
                        tint = LuminaColors.TextDim,
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Сначала удалите фон — затем здесь появится выбор подложки.",
                        color = LuminaColors.TextMuted,
                        fontSize = 11.sp,
                        lineHeight = 16.sp,
                    )
                }
                Spacer(Modifier.height(12.dp))
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .alpha(if (cutoutReady) 1f else 0.34f),
                verticalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                BackgroundOptions.all.chunked(4).forEach { rowOptions ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        rowOptions.forEach { option ->
                            BackgroundSwatchTile(
                                option = option,
                                selected = cutoutReady && document.background == option.style,
                                enabled = controlsEnabled && cutoutReady,
                                onClick = { onSelectBackground(option.style) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        repeat(4 - rowOptions.size) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            Text(
                text = when {
                    !cutoutReady ->
                        "Подложка станет доступна сразу после удаления фона."
                    document.background is BackgroundStyle.Transparent ->
                        "Выбран прозрачный фон. Экспортируйте в PNG, чтобы сохранить прозрачность, " +
                            "или в JPEG — тогда прозрачные участки станут белыми."
                    else ->
                        "Подложка применяется сразу и не меняет пиксели вырезанного объекта. " +
                            "Можно выбрать другой фон или вернуть прозрачность."
                },
                color = LuminaColors.TextMuted,
                fontSize = 11.sp,
                lineHeight = 16.sp,
            )
        }
    }
}

@Composable
private fun ModelOptionRow(
    model: AiModelId,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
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
                enabled = enabled,
                onClick = onClick,
            )
            .padding(11.dp),
        verticalAlignment = Alignment.Top,
    ) {
        SelectionDot(
            selected = selected,
            modifier = Modifier.padding(top = 1.dp),
        )
        Spacer(Modifier.width(9.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = model.displayName,
                    color = if (selected) LuminaColors.Text else LuminaColors.Text.copy(alpha = 0.9f),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
                Spacer(Modifier.width(7.dp))
                PillBadge(
                    text = model.tagline,
                    background = if (selected) LuminaColors.Accent.copy(alpha = 0.15f) else LuminaColors.PanelHigh,
                    contentColor = if (selected) LuminaColors.Accent else LuminaColors.TextMuted,
                )
                Spacer(Modifier.weight(1f))
                Spacer(Modifier.width(4.dp))
                Text(
                    text = model.downloadHint,
                    color = LuminaColors.TextDim,
                    fontSize = 10.sp,
                    maxLines = 1,
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = model.description,
                color = LuminaColors.TextMuted,
                fontSize = 11.sp,
                lineHeight = 15.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun BackgroundSwatchTile(
    option: BackgroundOption,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val outerShape = RoundedCornerShape(13.dp)
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = enabled,
                onClick = onClick,
            )
            .padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .clip(outerShape)
                .background(LuminaColors.Panel)
                .border(
                    width = if (selected) 2.dp else 1.dp,
                    color = if (selected) LuminaColors.Accent else LuminaColors.Border,
                    shape = outerShape,
                )
                .padding(if (selected) 3.dp else 2.dp),
        ) {
            val innerShape = RoundedCornerShape(9.dp)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(innerShape)
                    .then(swatchModifier(option.style)),
            )
            if (selected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(5.dp)
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(LuminaColors.Accent),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = null,
                        tint = LuminaColors.AccentText,
                        modifier = Modifier.size(12.dp),
                    )
                }
            }
        }
        Spacer(Modifier.height(5.dp))
        Text(
            text = option.title,
            color = if (selected) LuminaColors.Accent else LuminaColors.TextMuted,
            fontSize = 10.sp,
            lineHeight = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private fun swatchModifier(style: BackgroundStyle): Modifier = when (style) {
    BackgroundStyle.Transparent -> Modifier.drawBehind {
        drawCheckerboard(
            cellSize = 7.dp.toPx(),
            light = Color(0xFF3B4552),
            dark = Color(0xFF242B35),
        )
    }
    is BackgroundStyle.Solid -> Modifier.background(Color(style.argb))
    is BackgroundStyle.VerticalGradient -> Modifier.background(
        Brush.verticalGradient(listOf(Color(style.topArgb), Color(style.bottomArgb))),
    )
}
