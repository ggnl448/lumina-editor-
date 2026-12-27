package ru.lumina.photoeditor.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.lumina.photoeditor.ai.AiModelId
import ru.lumina.photoeditor.model.Adjustments
import ru.lumina.photoeditor.model.BackgroundStyle
import ru.lumina.photoeditor.model.CropRatio
import ru.lumina.photoeditor.model.EditorDocument
import ru.lumina.photoeditor.model.FilterPreset

/** Правая панель инструментов для широких экранов и планшетов. */
@Composable
fun RightPanel(
    document: EditorDocument,
    activeTab: EditorTab,
    enabled: Boolean,
    aiBusy: AiBusyState?,
    selectedModel: AiModelId,
    onSelectModel: (AiModelId) -> Unit,
    onPreviewAdjustments: (Adjustments) -> Unit,
    onCommitPreview: () -> Unit,
    onResetAdjustments: () -> Unit,
    onResetAll: () -> Unit,
    onApplyPreset: (FilterPreset) -> Unit,
    onRemoveBackground: (AiModelId) -> Unit,
    onSelectBackground: (BackgroundStyle) -> Unit,
    onRotateClockwise: () -> Unit,
    onRotateCounterClockwise: () -> Unit,
    onFlipHorizontal: () -> Unit,
    onFlipVertical: () -> Unit,
    onCrop: (CropRatio) -> Unit,
    panelWidth: Dp = 340.dp,
) {
    Box(
        modifier = Modifier
            .width(panelWidth)
            .fillMaxHeight()
            .background(LuminaColors.Panel)
            .navigationBarsPadding()
            .drawBehind {
                val stroke = 1.dp.toPx()
                drawLine(
                    color = LuminaColors.BorderSoft,
                    start = Offset(stroke / 2f, 0f),
                    end = Offset(stroke / 2f, size.height),
                    strokeWidth = stroke,
                )
            },
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 20.dp, top = 17.dp, bottom = 14.dp),
            ) {
                Text(
                    text = activeTab.title,
                    color = LuminaColors.Text,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = activeTab.subtitle,
                    color = LuminaColors.TextMuted,
                    fontSize = 12.sp,
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(LuminaColors.BorderSoft),
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 14.dp),
            ) {
                PanelTabContent(
                    document = document,
                    activeTab = activeTab,
                    enabled = enabled,
                    aiBusy = aiBusy,
                    selectedModel = selectedModel,
                    onSelectModel = onSelectModel,
                    onPreviewAdjustments = onPreviewAdjustments,
                    onCommitPreview = onCommitPreview,
                    onResetAdjustments = onResetAdjustments,
                    onResetAll = onResetAll,
                    onApplyPreset = onApplyPreset,
                    onRemoveBackground = onRemoveBackground,
                    onSelectBackground = onSelectBackground,
                    onRotateClockwise = onRotateClockwise,
                    onRotateCounterClockwise = onRotateCounterClockwise,
                    onFlipHorizontal = onFlipHorizontal,
                    onFlipVertical = onFlipVertical,
                    onCrop = onCrop,
                )
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

/** Компактная нижняя панель инструментов для смартфонов. */
@Composable
fun BottomEditorPanel(
    document: EditorDocument,
    activeTab: EditorTab,
    expanded: Boolean,
    panelHeight: Dp,
    enabled: Boolean,
    aiBusy: AiBusyState?,
    selectedModel: AiModelId,
    onToggleExpanded: () -> Unit,
    onSelectModel: (AiModelId) -> Unit,
    onPreviewAdjustments: (Adjustments) -> Unit,
    onCommitPreview: () -> Unit,
    onResetAdjustments: () -> Unit,
    onResetAll: () -> Unit,
    onApplyPreset: (FilterPreset) -> Unit,
    onRemoveBackground: (AiModelId) -> Unit,
    onSelectBackground: (BackgroundStyle) -> Unit,
    onRotateClockwise: () -> Unit,
    onRotateCounterClockwise: () -> Unit,
    onFlipHorizontal: () -> Unit,
    onFlipVertical: () -> Unit,
    onCrop: (CropRatio) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(LuminaColors.Panel)
            .drawBehind {
                val stroke = 1.dp.toPx()
                drawLine(
                    color = LuminaColors.Border,
                    start = Offset(0f, stroke / 2f),
                    end = Offset(size.width, stroke / 2f),
                    strokeWidth = stroke,
                )
            },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .clickable(onClick = onToggleExpanded)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = activeTab.title,
                    color = LuminaColors.Text,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = activeTab.subtitle,
                    color = LuminaColors.TextMuted,
                    fontSize = 11.sp,
                    maxLines = 1,
                )
            }
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(LuminaColors.PanelRaised),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (expanded) Icons.Filled.KeyboardArrowDown else Icons.Filled.KeyboardArrowUp,
                    contentDescription = if (expanded) "Свернуть панель" else "Развернуть панель",
                    tint = LuminaColors.TextMuted,
                    modifier = Modifier.size(20.dp),
                )
            }
        }

        if (expanded) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(LuminaColors.BorderSoft),
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(panelHeight)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                PanelTabContent(
                    document = document,
                    activeTab = activeTab,
                    enabled = enabled,
                    aiBusy = aiBusy,
                    selectedModel = selectedModel,
                    onSelectModel = onSelectModel,
                    onPreviewAdjustments = onPreviewAdjustments,
                    onCommitPreview = onCommitPreview,
                    onResetAdjustments = onResetAdjustments,
                    onResetAll = onResetAll,
                    onApplyPreset = onApplyPreset,
                    onRemoveBackground = onRemoveBackground,
                    onSelectBackground = onSelectBackground,
                    onRotateClockwise = onRotateClockwise,
                    onRotateCounterClockwise = onRotateCounterClockwise,
                    onFlipHorizontal = onFlipHorizontal,
                    onFlipVertical = onFlipVertical,
                    onCrop = onCrop,
                )
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun PanelTabContent(
    document: EditorDocument,
    activeTab: EditorTab,
    enabled: Boolean,
    aiBusy: AiBusyState?,
    selectedModel: AiModelId,
    onSelectModel: (AiModelId) -> Unit,
    onPreviewAdjustments: (Adjustments) -> Unit,
    onCommitPreview: () -> Unit,
    onResetAdjustments: () -> Unit,
    onResetAll: () -> Unit,
    onApplyPreset: (FilterPreset) -> Unit,
    onRemoveBackground: (AiModelId) -> Unit,
    onSelectBackground: (BackgroundStyle) -> Unit,
    onRotateClockwise: () -> Unit,
    onRotateCounterClockwise: () -> Unit,
    onFlipHorizontal: () -> Unit,
    onFlipVertical: () -> Unit,
    onCrop: (CropRatio) -> Unit,
) {
    when (activeTab) {
        EditorTab.ADJUST -> AdjustPanel(
            document = document,
            enabled = enabled,
            onPreviewAdjustments = onPreviewAdjustments,
            onCommitPreview = onCommitPreview,
            onResetAdjustments = onResetAdjustments,
            onResetAll = onResetAll,
        )

        EditorTab.PRESETS -> PresetsPanel(
            currentPresetId = document.presetId,
            enabled = enabled,
            onApplyPreset = onApplyPreset,
        )

        EditorTab.BACKGROUND -> BackgroundPanel(
            document = document,
            selectedModel = selectedModel,
            enabled = enabled,
            aiBusy = aiBusy,
            onSelectModel = onSelectModel,
            onRemoveBackground = onRemoveBackground,
            onSelectBackground = onSelectBackground,
        )

        EditorTab.GEOMETRY -> GeometryPanel(
            document = document,
            enabled = enabled,
            onRotateClockwise = onRotateClockwise,
            onRotateCounterClockwise = onRotateCounterClockwise,
            onFlipHorizontal = onFlipHorizontal,
            onFlipVertical = onFlipVertical,
            onCrop = onCrop,
        )
    }
}
