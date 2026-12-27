package ru.lumina.photoeditor.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.lumina.photoeditor.model.EditorDocument
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.min
import kotlin.math.roundToInt

private const val MIN_ZOOM = 0.25f
private const val MAX_ZOOM = 12f
private const val ZOOM_STEP = 1.25f
private const val MAX_FIT_SCALE = 4f

/**
 * Холст редактора: превью изображения с шахматной подложкой, тенью,
 * масштабированием жестом щипка (pinch-to-zoom) и перемещением.
 */
@Composable
fun EditorCanvas(
    document: EditorDocument,
    frame: PreviewFrame?,
    aiBusy: AiBusyState?,
    compact: Boolean,
    modifier: Modifier = Modifier,
) {
    val bitmap = frame?.bitmap
    val imageWidth = bitmap?.width ?: document.previewBase.width
    val imageHeight = bitmap?.height ?: document.previewBase.height

    var viewport by remember { mutableStateOf(IntSize.Zero) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var pan by remember { mutableStateOf(Offset.Zero) }

    val density = LocalDensity.current
    val horizontalPaddingPx = with(density) { (if (compact) 16.dp else 40.dp).toPx() }
    val topPaddingPx = with(density) { (if (compact) 18.dp else 56.dp).toPx() }
    val bottomPaddingPx = with(density) { (if (compact) 68.dp else 86.dp).toPx() }

    val fitScale = computeFitScale(
        viewport = viewport,
        imageWidth = imageWidth,
        imageHeight = imageHeight,
        horizontalPadding = horizontalPaddingPx,
        topPadding = topPaddingPx,
        bottomPadding = bottomPaddingPx,
    )

    LaunchedEffect(document.previewBase.image) {
        zoom = 1f
        pan = Offset.Zero
    }

    LaunchedEffect(viewport, fitScale, imageWidth, imageHeight) {
        pan = clampPan(pan, zoom, viewport, imageWidth, imageHeight, fitScale)
    }

    fun applyZoom(rawTargetZoom: Float) {
        val targetZoom = rawTargetZoom.coerceIn(MIN_ZOOM, MAX_ZOOM)
        if (targetZoom == zoom) return
        val ratio = targetZoom / zoom
        zoom = targetZoom
        pan = clampPan(pan * ratio, targetZoom, viewport, imageWidth, imageHeight, fitScale)
    }

    val canInteract = viewport.width > 0 && viewport.height > 0

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
            .background(Brush.verticalGradient(listOf(LuminaColors.CanvasTop, LuminaColors.CanvasBottom)))
            .drawBehind {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(LuminaColors.Accent.copy(alpha = 0.07f), Color.Transparent),
                        center = Offset(size.width * 0.5f, size.height * 0.44f),
                        radius = size.minDimension * 0.72f,
                    ),
                )
            }
            .onSizeChanged { viewport = it }
            .pointerInput(fitScale, viewport, imageWidth, imageHeight) {
                detectTransformGestures { _, panChange, zoomChange, _ ->
                    if (!canInteract) return@detectTransformGestures
                    val newZoom = (zoom * zoomChange).coerceIn(MIN_ZOOM, MAX_ZOOM)
                    val ratio = if (zoom > 0f) newZoom / zoom else 1f
                    zoom = newZoom
                    pan = clampPan(
                        pan = pan * ratio + panChange,
                        zoom = newZoom,
                        viewport = viewport,
                        imageWidth = imageWidth,
                        imageHeight = imageHeight,
                        fitScale = fitScale,
                    )
                }
            },
    ) {
        if (canInteract) {
            val fitWidthPx = imageWidth * fitScale
            val fitHeightPx = imageHeight * fitScale
            val imageShape = RoundedCornerShape(6.dp)
            val cellPx = with(density) { 14.dp.toPx() }

            Box(
                modifier = Modifier
                    .size(
                        width = with(density) { fitWidthPx.toDp() },
                        height = with(density) { fitHeightPx.toDp() },
                    )
                    .graphicsLayer {
                        scaleX = zoom
                        scaleY = zoom
                        translationX = pan.x
                        translationY = pan.y
                    },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .shadow(
                            elevation = 24.dp,
                            shape = imageShape,
                            clip = false,
                        )
                        .clip(imageShape)
                        .drawBehind {
                            drawCheckerboard(
                                cellSize = cellPx,
                                light = Color(0xFF2A323E),
                                dark = Color(0xFF1E252F),
                            )
                        }
                        .border(1.dp, Color.White.copy(alpha = 0.08f), imageShape),
                )

                if (bitmap != null) {
                    Image(
                        bitmap = bitmap,
                        contentDescription = "Предпросмотр изображения ${document.displayName}",
                        modifier = Modifier.matchParentSize(),
                        contentScale = ContentScale.FillBounds,
                        filterQuality = FilterQuality.High,
                    )
                }
            }
        }

        if (bitmap == null) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .clip(RoundedCornerShape(18.dp))
                    .background(LuminaColors.Panel.copy(alpha = 0.94f))
                    .border(1.dp, LuminaColors.BorderSoft, RoundedCornerShape(18.dp))
                    .padding(horizontal = 24.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(32.dp),
                    color = LuminaColors.Accent,
                    strokeWidth = 3.dp,
                    trackColor = LuminaColors.PanelHigh,
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "Готовим предпросмотр…",
                    color = LuminaColors.TextMuted,
                    fontSize = 12.sp,
                )
            }
        }

        if (document.cutoutAvailable) {
            val badgeShape = RoundedCornerShape(50)
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(if (compact) 12.dp else 18.dp)
                    .clip(badgeShape)
                    .background(LuminaColors.Panel.copy(alpha = 0.92f))
                    .border(1.dp, LuminaColors.Success.copy(alpha = 0.32f), badgeShape)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Filled.AutoAwesome,
                    contentDescription = null,
                    tint = LuminaColors.Success,
                    modifier = Modifier.size(14.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Фон удалён · ${document.cutoutModel.orEmpty()}",
                    color = LuminaColors.Text,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                )
            }
        }

        if (!compact) {
            Text(
                text = "Щипок — масштаб · перетаскивание — сдвиг",
                color = LuminaColors.TextDim,
                fontSize = 10.sp,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(18.dp)
                    .clip(RoundedCornerShape(50))
                    .background(LuminaColors.Panel.copy(alpha = 0.72f))
                    .padding(horizontal = 11.dp, vertical = 6.dp),
            )
        }

        val scale = fitScale * zoom
        val zoomPercent = (scale * 100f).roundToInt().coerceAtLeast(1)
        val isFit = abs(zoom - 1f) < 0.001f && pan == Offset.Zero
        val isActualSize = abs(scale - 1f) < 0.01f

        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = if (compact) 10.dp else 20.dp),
            shape = RoundedCornerShape(50),
            color = LuminaColors.Panel.copy(alpha = 0.95f),
            border = BorderStroke(1.dp, LuminaColors.Border),
            shadowElevation = 12.dp,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CanvasIconButton(
                    icon = Icons.Filled.ZoomOut,
                    contentDescription = "Уменьшить",
                    enabled = canInteract && zoom > MIN_ZOOM + 0.001f,
                    onClick = { applyZoom(zoom / ZOOM_STEP) },
                )
                Text(
                    text = "$zoomPercent%",
                    color = LuminaColors.Text,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.width(46.dp),
                )
                CanvasIconButton(
                    icon = Icons.Filled.ZoomIn,
                    contentDescription = "Увеличить",
                    enabled = canInteract && zoom < MAX_ZOOM - 0.001f,
                    onClick = { applyZoom(zoom * ZOOM_STEP) },
                )
                Spacer(Modifier.width(2.dp))
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(20.dp)
                        .background(LuminaColors.Border),
                )
                Spacer(Modifier.width(2.dp))
                CanvasTextButton(
                    text = if (compact) "Вписать" else "По размеру",
                    active = isFit,
                    enabled = canInteract,
                    onClick = {
                        zoom = 1f
                        pan = Offset.Zero
                    },
                )
                CanvasTextButton(
                    text = "1:1",
                    active = isActualSize,
                    enabled = canInteract,
                    onClick = { applyZoom(1f / fitScale) },
                )
            }
        }

        if (aiBusy != null) {
            AiBusyOverlay(aiBusy = aiBusy)
        }
    }
}

@Composable
private fun CanvasIconButton(
    icon: ImageVector,
    contentDescription: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(34.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (enabled) LuminaColors.Text else LuminaColors.TextDim.copy(alpha = 0.4f),
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun CanvasTextButton(
    text: String,
    active: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(50))
            .background(if (active) LuminaColors.Accent.copy(alpha = 0.14f) else Color.Transparent)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = when {
                !enabled -> LuminaColors.TextDim.copy(alpha = 0.4f)
                active -> LuminaColors.Accent
                else -> LuminaColors.TextMuted
            },
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
        )
    }
}

@Composable
private fun AiBusyOverlay(aiBusy: AiBusyState) {
    val cardShape = RoundedCornerShape(22.dp)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xB8070A0F))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(min = 280.dp, max = 420.dp)
                .fillMaxWidth(0.88f)
                .clip(cardShape)
                .background(LuminaColors.PanelRaised)
                .border(1.dp, LuminaColors.Accent.copy(alpha = 0.26f), cardShape)
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(LuminaColors.Accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(26.dp),
                    color = LuminaColors.Accent,
                    strokeWidth = 3.dp,
                    trackColor = LuminaColors.Accent.copy(alpha = 0.18f),
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = "Удаляю фон…",
                color = LuminaColors.Text,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = aiBusy.stage,
                color = LuminaColors.TextMuted,
                fontSize = 13.sp,
                lineHeight = 19.sp,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(LuminaColors.Panel)
                    .border(1.dp, LuminaColors.BorderSoft, RoundedCornerShape(12.dp))
                    .padding(11.dp),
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
                    text = "Режим ${aiBusy.model.displayName}. При доступности локального сервиса " +
                        "127.0.0.1:3927 используется нейросеть, иначе — быстрый авто-контур на устройстве.",
                    color = LuminaColors.TextMuted,
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                )
            }
        }
    }
}

private fun computeFitScale(
    viewport: IntSize,
    imageWidth: Int,
    imageHeight: Int,
    horizontalPadding: Float,
    topPadding: Float,
    bottomPadding: Float,
): Float {
    if (viewport.width <= 0 || viewport.height <= 0 || imageWidth <= 0 || imageHeight <= 0) {
        return 1f
    }
    val availableWidth = (viewport.width - horizontalPadding * 2f).coerceAtLeast(64f)
    val availableHeight = (viewport.height - topPadding - bottomPadding).coerceAtLeast(64f)
    val scale = min(availableWidth / imageWidth.toFloat(), availableHeight / imageHeight.toFloat())
    return scale.coerceIn(0.0001f, MAX_FIT_SCALE)
}

private fun clampPan(
    pan: Offset,
    zoom: Float,
    viewport: IntSize,
    imageWidth: Int,
    imageHeight: Int,
    fitScale: Float,
): Offset {
    if (viewport.width <= 0 || viewport.height <= 0) return Offset.Zero
    val baseScale = fitScale * zoom
    val displayedWidth = imageWidth * baseScale
    val displayedHeight = imageHeight * baseScale
    val maxX = ((displayedWidth - viewport.width) / 2f).coerceAtLeast(0f)
    val maxY = ((displayedHeight - viewport.height) / 2f).coerceAtLeast(0f)
    return Offset(
        x = pan.x.coerceIn(-maxX, maxX),
        y = pan.y.coerceIn(-maxY, maxY),
    )
}

internal fun DrawScope.drawCheckerboard(cellSize: Float, light: Color, dark: Color) {
    drawRect(color = light)
    if (cellSize <= 0f) return
    val columns = ceil(size.width / cellSize).toInt()
    val rows = ceil(size.height / cellSize).toInt()
    for (row in 0 until rows) {
        for (column in 0 until columns) {
            if ((row + column) % 2 == 0) continue
            val x = column * cellSize
            val y = row * cellSize
            val w = min(cellSize, size.width - x).coerceAtLeast(0f)
            val h = min(cellSize, size.height - y).coerceAtLeast(0f)
            if (w > 0f && h > 0f) {
                drawRect(
                    color = dark,
                    topLeft = Offset(x, y),
                    size = Size(w, h),
                )
            }
        }
    }
}
