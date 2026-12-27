package ru.lumina.photoeditor.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun ToolRail(
    activeTab: EditorTab,
    onSelectTab: (EditorTab) -> Unit,
) {
    Box(
        modifier = Modifier
            .width(84.dp)
            .fillMaxHeight()
            .background(LuminaColors.Panel)
            .navigationBarsPadding()
            .drawBehind {
                val stroke = 1.dp.toPx()
                drawLine(
                    color = LuminaColors.BorderSoft,
                    start = Offset(size.width - stroke / 2f, 0f),
                    end = Offset(size.width - stroke / 2f, size.height),
                    strokeWidth = stroke,
                )
            },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight()
                .padding(horizontal = 8.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            EditorTab.entries.forEach { tab ->
                ToolRailItem(
                    tab = tab,
                    active = tab == activeTab,
                    onClick = { onSelectTab(tab) },
                )
                Spacer(Modifier.height(8.dp))
            }

            Spacer(Modifier.weight(1f))

            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(LuminaColors.Success),
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "ИИ\nлокально",
                color = LuminaColors.TextDim,
                fontSize = 9.sp,
                lineHeight = 12.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "v1.0",
                color = LuminaColors.TextDim.copy(alpha = 0.7f),
                fontSize = 9.sp,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
fun BottomToolBar(
    activeTab: EditorTab,
    panelExpanded: Boolean,
    onSelectTab: (EditorTab) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(LuminaColors.Panel)
            .drawBehind {
                val stroke = 1.dp.toPx()
                drawLine(
                    color = LuminaColors.BorderSoft,
                    start = Offset(0f, stroke / 2f),
                    end = Offset(size.width, stroke / 2f),
                    strokeWidth = stroke,
                )
            }
            .navigationBarsPadding()
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        EditorTab.entries.forEach { tab ->
            val active = tab == activeTab && panelExpanded
            val shape = RoundedCornerShape(14.dp)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(54.dp)
                    .clip(shape)
                    .background(if (active) LuminaColors.PanelHigh else Color.Transparent)
                    .then(
                        if (active) Modifier.border(1.dp, LuminaColors.Accent.copy(alpha = 0.32f), shape)
                        else Modifier,
                    )
                    .clickable { onSelectTab(tab) }
                    .testTag("tab_${tab.name.lowercase()}"),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = tab.icon(),
                        contentDescription = tab.title,
                        tint = if (active) LuminaColors.Accent else LuminaColors.TextMuted,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = tab.title,
                        color = if (active) LuminaColors.Text else LuminaColors.TextMuted,
                        fontSize = 10.sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun ToolRailItem(
    tab: EditorTab,
    active: Boolean,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(16.dp)
    val baseModifier = Modifier
        .fillMaxWidth()
        .height(72.dp)
        .clip(shape)
        .background(if (active) LuminaColors.PanelHigh else Color.Transparent)
    val borderedModifier = if (active) {
        baseModifier.border(1.dp, LuminaColors.Accent.copy(alpha = 0.32f), shape)
    } else {
        baseModifier
    }

    Box(
        modifier = borderedModifier
            .clickable(onClick = onClick)
            .testTag("tab_${tab.name.lowercase()}"),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        if (active) LuminaColors.Accent.copy(alpha = 0.15f) else Color.Transparent,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = tab.icon(),
                    contentDescription = tab.title,
                    tint = if (active) LuminaColors.Accent else LuminaColors.TextMuted,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(Modifier.height(5.dp))
            Text(
                text = tab.title,
                color = if (active) LuminaColors.Text else LuminaColors.TextMuted,
                fontSize = 11.sp,
                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
            )
        }
    }
}

private fun EditorTab.icon(): ImageVector = when (this) {
    EditorTab.ADJUST -> Icons.Filled.Tune
    EditorTab.PRESETS -> Icons.Filled.Palette
    EditorTab.BACKGROUND -> Icons.Filled.Wallpaper
    EditorTab.GEOMETRY -> Icons.Filled.Crop
}
