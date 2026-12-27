package ru.lumina.photoeditor

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.lumina.photoeditor.ai.AiBackgroundRemover
import ru.lumina.photoeditor.ai.AiModelId
import ru.lumina.photoeditor.ai.AiServiceManager
import ru.lumina.photoeditor.editor.EditorController
import ru.lumina.photoeditor.imaging.ImageFiles
import ru.lumina.photoeditor.imaging.ImagePipeline
import ru.lumina.photoeditor.model.ExportFormat
import ru.lumina.photoeditor.ui.AiBusyState
import ru.lumina.photoeditor.ui.BlockingOverlay
import ru.lumina.photoeditor.ui.BottomEditorPanel
import ru.lumina.photoeditor.ui.BottomToolBar
import ru.lumina.photoeditor.ui.EditorCanvas
import ru.lumina.photoeditor.ui.EditorTab
import ru.lumina.photoeditor.ui.EmptyState
import ru.lumina.photoeditor.ui.ErrorDialog
import ru.lumina.photoeditor.ui.ErrorInfo
import ru.lumina.photoeditor.ui.ExportOverlay
import ru.lumina.photoeditor.ui.FileDialogs
import ru.lumina.photoeditor.ui.LuminaColors
import ru.lumina.photoeditor.ui.LuminaTheme
import ru.lumina.photoeditor.ui.PreviewFrame
import ru.lumina.photoeditor.ui.RightPanel
import ru.lumina.photoeditor.ui.ToolRail
import ru.lumina.photoeditor.ui.TopBar
import java.util.Locale
import kotlin.math.roundToInt

private data class PendingExport(
    val format: ExportFormat,
    val quality: Int,
    val fileName: String,
)

@Composable
fun App() {
    LuminaTheme {
        val context = LocalContext.current
        val controller = remember { EditorController() }
        val document = controller.document
        val scope = rememberCoroutineScope()
        val snackbarHostState = remember { SnackbarHostState() }

        val aiManager = remember { AiServiceManager() }
        val aiRemover = remember(aiManager) { AiBackgroundRemover(aiManager) }
        DisposableEffect(aiManager) {
            onDispose { aiManager.close() }
        }

        var activeTab by remember { mutableStateOf(EditorTab.ADJUST) }
        var panelExpanded by remember { mutableStateOf(true) }
        var previewFrame by remember { mutableStateOf<PreviewFrame?>(null) }
        var selectedModel by remember { mutableStateOf(AiModelId.RMBG) }
        var aiBusy by remember { mutableStateOf<AiBusyState?>(null) }
        var loadingTitle by remember { mutableStateOf<String?>(null) }
        var exportingName by remember { mutableStateOf<String?>(null) }
        var exportOpen by remember { mutableStateOf(false) }
        var pendingExport by remember { mutableStateOf<PendingExport?>(null) }
        var errorInfo by remember { mutableStateOf<ErrorInfo?>(null) }

        val busy = aiBusy != null || loadingTitle != null || exportingName != null

        fun showMessage(message: String) {
            scope.launch {
                snackbarHostState.currentSnackbarData?.dismiss()
                snackbarHostState.showSnackbar(
                    message = message,
                    duration = SnackbarDuration.Short,
                )
            }
        }

        BackHandler(enabled = exportOpen) {
            exportOpen = false
        }

        // Zero-permission Android Photo Picker
        val pickImageLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.PickVisualMedia(),
        ) { uri ->
            if (uri == null) return@rememberLauncherForActivityResult
            loadingTitle = "Открываю изображение…"
            scope.launch {
                try {
                    val bundle = withContext(Dispatchers.IO) {
                        ImageFiles.loadBundle(context.applicationContext, uri)
                    }
                    exportOpen = false
                    previewFrame = null
                    panelExpanded = true
                    controller.load(bundle)
                    if (bundle.downscaled) {
                        showMessage(
                            "Фото уменьшено до ${bundle.image.width} × ${bundle.image.height} px " +
                                "для плавной работы",
                        )
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    errorInfo = ErrorInfo(
                        title = "Не удалось открыть изображение",
                        message = e.message ?: "Не удалось прочитать выбранный файл.",
                        hint = "Поддерживаются PNG, JPG, JPEG, WebP, BMP и GIF (первый кадр).",
                    )
                } finally {
                    loadingTitle = null
                }
            }
        }

        // Export PNG via CreateDocument
        val exportPngLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.CreateDocument("image/png"),
        ) { uri ->
            val request = pendingExport
            pendingExport = null
            val target = controller.document
            if (uri == null || request == null || target == null) return@rememberLauncherForActivityResult
            exportingName = request.fileName
            scope.launch {
                try {
                    val bytes = withContext(Dispatchers.Default) {
                        val rendered = ImagePipeline.render(
                            source = target.base,
                            adjustments = target.adjustments,
                            background = target.effectiveBackground,
                            flattenAlpha = false,
                        )
                        ImageFiles.encodePng(rendered)
                    }
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(bytes)
                        } ?: error("Не удалось открыть файл для записи.")
                    }
                    showMessage("Сохранено: ${request.fileName} · ${formatSize(bytes.size)}")
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    errorInfo = ErrorInfo(
                        title = "Не удалось сохранить файл",
                        message = e.message ?: "Ошибка записи файла.",
                        hint = "Попробуйте выбрать другую папку для сохранения.",
                    )
                } finally {
                    exportingName = null
                }
            }
        }

        // Export JPEG via CreateDocument
        val exportJpegLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.CreateDocument("image/jpeg"),
        ) { uri ->
            val request = pendingExport
            pendingExport = null
            val target = controller.document
            if (uri == null || request == null || target == null) return@rememberLauncherForActivityResult
            exportingName = request.fileName
            scope.launch {
                try {
                    val bytes = withContext(Dispatchers.Default) {
                        val rendered = ImagePipeline.render(
                            source = target.base,
                            adjustments = target.adjustments,
                            background = target.effectiveBackground,
                            flattenAlpha = true,
                            flattenColor = 0xFFFFFFFF.toInt(),
                        )
                        ImageFiles.encodeJpeg(rendered, request.quality / 100f)
                    }
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(bytes)
                        } ?: error("Не удалось открыть файл для записи.")
                    }
                    showMessage("Сохранено: ${request.fileName} · ${formatSize(bytes.size)}")
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    errorInfo = ErrorInfo(
                        title = "Не удалось сохранить файл",
                        message = e.message ?: "Ошибка записи файла.",
                        hint = "Попробуйте выбрать другую папку для сохранения.",
                    )
                } finally {
                    exportingName = null
                }
            }
        }

        // Перерисовка превью при каждом изменении документа
        LaunchedEffect(document) {
            val target = document
            if (target == null) {
                previewFrame = null
                return@LaunchedEffect
            }

            val frame = withContext(Dispatchers.Default) {
                val contextCoroutine = currentCoroutineContext()
                val rendered = ImagePipeline.render(
                    source = target.previewBase,
                    adjustments = target.adjustments,
                    background = target.effectiveBackground,
                    flattenAlpha = false,
                    checkCancelled = {
                        if (!contextCoroutine.isActive) {
                            throw CancellationException("Предпросмотр устарел")
                        }
                    },
                )
                PreviewFrame(
                    document = target,
                    bitmap = rendered.asImageBitmap(),
                )
            }
            previewFrame = frame
        }

        val handleOpen: () -> Unit = {
            if (!busy) {
                pickImageLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                )
            }
        }

        val handleRemoveBackground: (AiModelId) -> Unit = { model ->
            val target = controller.document
            if (target != null && !busy && !exportOpen) {
                selectedModel = model
                aiBusy = AiBusyState(model = model, stage = "Подготовка к обработке…")
                scope.launch {
                    try {
                        val outcome = aiRemover.removeBackground(target, model) { stage ->
                            if (aiBusy != null) {
                                aiBusy = AiBusyState(model = model, stage = stage)
                            }
                        }
                        aiBusy = null
                        if (controller.applyAiCutout(target, outcome)) {
                            val modeHint = if (outcome.usedRemoteServer) "" else " · авто-контур"
                            showMessage(
                                "Фон удалён: ${outcome.model.displayName}$modeHint · ${formatDuration(outcome.durationMs)}",
                            )
                        } else {
                            showMessage("Изображение изменилось во время обработки — результат не применён")
                        }
                    } catch (e: CancellationException) {
                        aiBusy = null
                        throw e
                    } catch (e: Exception) {
                        aiBusy = null
                        errorInfo = ErrorInfo(
                            title = "Не удалось удалить фон",
                            message = e.message ?: "Ошибка при обработке изображения.",
                            hint = "Попробуйте выбрать другое изображение или модель.",
                        )
                    }
                }
            }
        }

        val handleExport: (ExportFormat, Int) -> Unit = { format, quality ->
            val target = controller.document
            if (target != null && !busy) {
                val suggestedName = FileDialogs.defaultExportName(target.displayName, format)
                pendingExport = PendingExport(format = format, quality = quality, fileName = suggestedName)
                exportOpen = false
                if (format == ExportFormat.PNG) {
                    exportPngLauncher.launch(suggestedName)
                } else {
                    exportJpegLauncher.launch(suggestedName)
                }
            }
        }

        val handleKeyEvent: (KeyEvent) -> Boolean = { event ->
            if (event.type != KeyEventType.KeyDown) {
                false
            } else {
                val primaryModifier = event.isCtrlPressed || event.isMetaPressed
                when {
                    event.key == Key.Escape && exportOpen -> {
                        exportOpen = false
                        true
                    }
                    exportOpen || busy -> false
                    primaryModifier && event.key == Key.O -> {
                        handleOpen()
                        true
                    }
                    primaryModifier && event.key == Key.S -> {
                        if (document != null) {
                            exportOpen = true
                            true
                        } else {
                            false
                        }
                    }
                    primaryModifier && event.isShiftPressed && event.key == Key.Z -> {
                        if (document != null) {
                            controller.redo()
                            true
                        } else {
                            false
                        }
                    }
                    primaryModifier && event.key == Key.Z -> {
                        if (document != null) {
                            controller.undo()
                            true
                        } else {
                            false
                        }
                    }
                    primaryModifier && event.key == Key.Y -> {
                        if (document != null) {
                            controller.redo()
                            true
                        } else {
                            false
                        }
                    }
                    else -> false
                }
            }
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(LuminaColors.Bg)
                .onPreviewKeyEvent(handleKeyEvent)
                .focusable(),
        ) {
            val compact = maxWidth < 840.dp
            val sidePanelWidth = if (maxWidth >= 1100.dp) 360.dp else 300.dp
            val bottomPanelHeight = (maxHeight * 0.34f).coerceIn(220.dp, 340.dp)

            Column(modifier = Modifier.fillMaxSize()) {
                TopBar(
                    document = document,
                    canUndo = controller.canUndo,
                    canRedo = controller.canRedo,
                    enabled = !busy,
                    compact = compact,
                    onUndo = { controller.undo() },
                    onRedo = { controller.redo() },
                    onOpen = handleOpen,
                    onExport = {
                        if (document != null && !busy) exportOpen = true
                    },
                )

                if (document == null) {
                    EmptyState(
                        onOpen = handleOpen,
                        enabled = !busy,
                        compact = compact,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                    )
                } else if (compact) {
                    EditorCanvas(
                        document = document,
                        frame = previewFrame,
                        aiBusy = aiBusy,
                        compact = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                    )
                    BottomEditorPanel(
                        document = document,
                        activeTab = activeTab,
                        expanded = panelExpanded,
                        panelHeight = bottomPanelHeight,
                        enabled = !busy,
                        aiBusy = aiBusy,
                        selectedModel = selectedModel,
                        onToggleExpanded = { panelExpanded = !panelExpanded },
                        onSelectModel = { selectedModel = it },
                        onPreviewAdjustments = { adjustments ->
                            controller.previewAdjustments(adjustments)
                        },
                        onCommitPreview = { controller.commitPreview() },
                        onResetAdjustments = { controller.resetAdjustments() },
                        onResetAll = { controller.resetAll() },
                        onApplyPreset = { preset -> controller.applyPreset(preset) },
                        onRemoveBackground = handleRemoveBackground,
                        onSelectBackground = { style -> controller.setBackground(style) },
                        onRotateClockwise = { controller.rotateClockwise() },
                        onRotateCounterClockwise = { controller.rotateCounterClockwise() },
                        onFlipHorizontal = { controller.flipHorizontal() },
                        onFlipVertical = { controller.flipVertical() },
                        onCrop = { ratio ->
                            val applied = controller.cropToRatio(ratio)
                            if (!applied) {
                                showMessage("Пропорции ${ratio.label} уже соответствуют кадру")
                            }
                        },
                    )
                    BottomToolBar(
                        activeTab = activeTab,
                        panelExpanded = panelExpanded,
                        onSelectTab = { tab ->
                            if (tab == activeTab) {
                                panelExpanded = !panelExpanded
                            } else {
                                activeTab = tab
                                panelExpanded = true
                            }
                        },
                    )
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                    ) {
                        ToolRail(
                            activeTab = activeTab,
                            onSelectTab = { activeTab = it },
                        )
                        EditorCanvas(
                            document = document,
                            frame = previewFrame,
                            aiBusy = aiBusy,
                            compact = false,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                        )
                        RightPanel(
                            document = document,
                            activeTab = activeTab,
                            enabled = !busy,
                            aiBusy = aiBusy,
                            selectedModel = selectedModel,
                            onSelectModel = { selectedModel = it },
                            onPreviewAdjustments = { adjustments ->
                                controller.previewAdjustments(adjustments)
                            },
                            onCommitPreview = { controller.commitPreview() },
                            onResetAdjustments = { controller.resetAdjustments() },
                            onResetAll = { controller.resetAll() },
                            onApplyPreset = { preset -> controller.applyPreset(preset) },
                            onRemoveBackground = handleRemoveBackground,
                            onSelectBackground = { style -> controller.setBackground(style) },
                            onRotateClockwise = { controller.rotateClockwise() },
                            onRotateCounterClockwise = { controller.rotateCounterClockwise() },
                            onFlipHorizontal = { controller.flipHorizontal() },
                            onFlipVertical = { controller.flipVertical() },
                            onCrop = { ratio ->
                                val applied = controller.cropToRatio(ratio)
                                if (!applied) {
                                    showMessage("Пропорции ${ratio.label} уже соответствуют кадру")
                                }
                            },
                            panelWidth = sidePanelWidth,
                        )
                    }
                }
            }

            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 18.dp),
            ) { data ->
                Snackbar(
                    snackbarData = data,
                    shape = RoundedCornerShape(14.dp),
                    containerColor = LuminaColors.PanelHigh,
                    contentColor = LuminaColors.Text,
                    actionColor = LuminaColors.Accent,
                )
            }

            if (exportOpen && document != null) {
                ExportOverlay(
                    document = document,
                    onDismiss = { exportOpen = false },
                    onConfirm = handleExport,
                )
            }

            loadingTitle?.let { title ->
                BlockingOverlay(
                    title = title,
                    subtitle = "Подготовка изображения…",
                    note = null,
                )
            }
            exportingName?.let { name ->
                BlockingOverlay(
                    title = "Сохраняю файл…",
                    subtitle = name,
                    note = "Изображение обрабатывается и кодируется в полном разрешении.",
                )
            }

            errorInfo?.let { info ->
                ErrorDialog(
                    info = info,
                    onDismiss = { errorInfo = null },
                )
            }
        }
    }
}

private fun formatDuration(durationMs: Long): String {
    val seconds = durationMs.coerceAtLeast(0L) / 1000.0
    return if (seconds >= 10.0) {
        "${seconds.roundToInt()} с"
    } else {
        String.format(Locale.US, "%.1f с", seconds)
    }
}

private fun formatSize(bytes: Int): String {
    val kilobytes = bytes / 1024.0
    return if (kilobytes >= 1024.0) {
        String.format(Locale.US, "%.2f МБ", kilobytes / 1024.0)
    } else {
        "${kilobytes.roundToInt().coerceAtLeast(1)} КБ"
    }
}
