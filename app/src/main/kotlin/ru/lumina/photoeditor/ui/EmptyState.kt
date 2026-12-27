package ru.lumina.photoeditor.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.FolderOpen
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun EmptyState(
    onOpen: () -> Unit,
    enabled: Boolean,
    compact: Boolean,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(LuminaColors.CanvasTop, LuminaColors.Bg)))
            .drawBehind {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(LuminaColors.Accent.copy(alpha = 0.15f), Color.Transparent),
                        center = Offset(size.width * 0.50f, size.height * 0.18f),
                        radius = size.minDimension * 0.78f,
                    ),
                )
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFF3E6FB5).copy(alpha = 0.13f), Color.Transparent),
                        center = Offset(size.width * 0.86f, size.height * 0.90f),
                        radius = size.minDimension * 0.62f,
                    ),
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = if (compact) 20.dp else 24.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Бейдж
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(LuminaColors.Accent.copy(alpha = 0.12f))
                    .border(
                        width = 1.dp,
                        color = LuminaColors.Accent.copy(alpha = 0.28f),
                        shape = RoundedCornerShape(50),
                    )
                    .padding(horizontal = 14.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Filled.AutoAwesome,
                    contentDescription = null,
                    tint = LuminaColors.Accent,
                    modifier = Modifier.size(14.dp),
                )
                Spacer(Modifier.width(7.dp))
                Text(
                    text = "ЛОКАЛЬНАЯ ОБРАБОТКА · БЕЗ ОБЛАКА",
                    color = LuminaColors.Accent,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.2.sp,
                )
            }

            Spacer(Modifier.height(if (compact) 18.dp else 22.dp))

            Text(
                text = "Редактор, который\nубирает лишнее",
                color = LuminaColors.Text,
                fontSize = if (compact) 30.sp else 42.sp,
                lineHeight = if (compact) 36.sp else 50.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.6).sp,
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(14.dp))

            Text(
                text = "Lumina — фоторедактор на Kotlin и Jetpack Compose. " +
                    "Удаляйте фон локально или через сервис Lumina AI, настраивайте свет и цвет, " +
                    "выбирайте новую подложку и экспортируйте результат в PNG или JPEG.",
                color = LuminaColors.TextMuted,
                fontSize = if (compact) 13.sp else 14.sp,
                lineHeight = if (compact) 20.sp else 22.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(max = 620.dp),
            )

            Spacer(Modifier.height(24.dp))

            LuminaPrimaryButton(
                text = "Открыть фотографию",
                onClick = onOpen,
                enabled = enabled,
                icon = Icons.Filled.FolderOpen,
                height = 54.dp,
                modifier = Modifier
                    .widthIn(min = 240.dp, max = 280.dp)
                    .then(if (compact) Modifier.fillMaxWidth(0.86f) else Modifier.width(260.dp))
                    .testTag("empty_open_button"),
            )

            Spacer(Modifier.height(12.dp))

            Text(
                text = "PNG · JPG · JPEG · WebP · BMP · GIF",
                color = LuminaColors.TextDim,
                fontSize = 11.sp,
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(if (compact) 28.dp else 38.dp))

            if (compact) {
                Column(
                    modifier = Modifier.fillMaxWidth().widthIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    FeatureCard(
                        icon = Icons.Filled.AutoAwesome,
                        title = "Удаление фона",
                        description = "Режимы RMBG-1.4 и MODNet через локальный ИИ-сервис или автономный авто-контур.",
                        horizontal = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    FeatureCard(
                        icon = Icons.Filled.Tune,
                        title = "Свет, цвет и фильтры",
                        description = "9 точных настроек, 9 пресетов и геометрия кадра.",
                        horizontal = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    FeatureCard(
                        icon = Icons.Filled.Wallpaper,
                        title = "Новый фон и экспорт",
                        description = "12 подложек, PNG с прозрачностью или JPEG с выбором качества.",
                        horizontal = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            } else {
                Row(
                    modifier = Modifier.height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FeatureCard(
                        icon = Icons.Filled.AutoAwesome,
                        title = "Удаление фона",
                        description = "Режимы RMBG-1.4 и MODNet через локальный ИИ-сервис или автономный авто-контур.",
                        horizontal = false,
                        modifier = Modifier.width(200.dp).fillMaxHeight(),
                    )
                    FeatureCard(
                        icon = Icons.Filled.Tune,
                        title = "Свет, цвет и фильтры",
                        description = "9 точных настроек, 9 пресетов и геометрия кадра.",
                        horizontal = false,
                        modifier = Modifier.width(200.dp).fillMaxHeight(),
                    )
                    FeatureCard(
                        icon = Icons.Filled.Wallpaper,
                        title = "Новый фон и экспорт",
                        description = "12 подложек, PNG с прозрачностью или JPEG с выбором качества.",
                        horizontal = false,
                        modifier = Modifier.width(200.dp).fillMaxHeight(),
                    )
                }
            }
        }
    }
}

@Composable
private fun FeatureCard(
    icon: ImageVector,
    title: String,
    description: String,
    horizontal: Boolean,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(18.dp)
    if (horizontal) {
        Row(
            modifier = modifier
                .clip(shape)
                .background(LuminaColors.Panel.copy(alpha = 0.82f))
                .border(1.dp, LuminaColors.BorderSoft, shape)
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(LuminaColors.Accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = LuminaColors.Accent,
                    modifier = Modifier.size(19.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = LuminaColors.Text,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = description,
                    color = LuminaColors.TextMuted,
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                )
            }
        }
    } else {
        Column(
            modifier = modifier
                .clip(shape)
                .background(LuminaColors.Panel.copy(alpha = 0.82f))
                .border(1.dp, LuminaColors.BorderSoft, shape)
                .padding(16.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(LuminaColors.Accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = LuminaColors.Accent,
                    modifier = Modifier.size(19.dp),
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = title,
                color = LuminaColors.Text,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(5.dp))
            Text(
                text = description,
                color = LuminaColors.TextMuted,
                fontSize = 11.sp,
                lineHeight = 16.sp,
            )
        }
    }
}
