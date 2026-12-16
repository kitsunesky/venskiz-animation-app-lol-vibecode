package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixNormal
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Circle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.CropSquare
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.NearMe
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.engine.HtmlAnimationExporter
import com.example.engine.VectorStageRenderer
import com.example.model.StudioTool
import com.example.model.VectorFilterType
import com.example.ui.components.FiltersFxSheet
import com.example.ui.components.LayerManagerSheet
import com.example.ui.components.ProjectSettingsSheet
import com.example.ui.components.StyleAndTransformSheet
import com.example.ui.components.TimelineDock
import com.example.ui.components.VectorStageCanvas
import com.example.viewmodel.SaveStatus
import com.example.viewmodel.StudioUiState
import com.example.viewmodel.StudioViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

private enum class ActiveInspectorSheet {
    NONE,
    FILTERS,
    STYLE,
    LAYERS,
    SETTINGS,
}

@Composable
fun StudioEditorScreen(
    viewModel: StudioViewModel,
    onNavigateBack: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var activeSheet by remember { mutableStateOf(ActiveInspectorSheet.NONE) }

    BackHandler {
        if (uiState.isTheatreMode) {
            viewModel.setTheatreMode(false)
        } else {
            viewModel.pausePlayback()
            viewModel.saveToCloudNow()
            onNavigateBack()
        }
    }

    LaunchedEffect(uiState.statusBanner) {
        val msg = uiState.statusBanner
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearBanner()
        }
    }

    if (uiState.isTheatreMode) {
        TheatrePreviewScreen(
            uiState = uiState,
            onTogglePlay = viewModel::togglePlay,
            onExit = { viewModel.setTheatreMode(false) }
        )
        return
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            StudioTopBar(
                uiState = uiState,
                onBack = {
                    viewModel.pausePlayback()
                    viewModel.saveToCloudNow()
                    onNavigateBack()
                },
                onSaveNow = viewModel::saveToCloudNow,
                onUndo = viewModel::undo,
                onRedo = viewModel::redo,
                onToggleOnionSkin = viewModel::toggleOnionSkin,
                onOpenFilters = { activeSheet = ActiveInspectorSheet.FILTERS },
                onOpenLayers = { activeSheet = ActiveInspectorSheet.LAYERS },
                onOpenSettings = { activeSheet = ActiveInspectorSheet.SETTINGS },
            )
        }
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            val isWideLayout = maxWidth >= 720.dp

            Column(modifier = Modifier.fillMaxSize()) {
                if (isWideLayout) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        StudioToolPalette(
                            vertical = true,
                            selectedTool = uiState.selectedTool,
                            strokeColor = uiState.strokeColor,
                            fillColor = uiState.fillColor,
                            hasSelection = uiState.selectedShapeId != null,
                            onSelectTool = viewModel::selectTool,
                            onOpenStyle = { activeSheet = ActiveInspectorSheet.STYLE },
                        )
                        VectorStageCanvas(
                            project = uiState.project,
                            currentFrame = uiState.currentFrame,
                            activeLayerId = uiState.activeLayerId,
                            selectedTool = uiState.selectedTool,
                            selectedShapeId = uiState.selectedShapeId,
                            strokeColor = uiState.strokeColor,
                            fillColor = uiState.fillColor,
                            strokeWidth = uiState.strokeWidth,
                            filledShape = uiState.filledShape,
                            isPlaying = uiState.isPlaying,
                            onTapSelect = viewModel::onStageTapSelect,
                            onTapErase = viewModel::onStageTapErase,
                            onAddShape = viewModel::addDrawnShape,
                            onDragSelectedDelta = viewModel::translateSelectedShape,
                            modifier = Modifier.weight(1f)
                        )
                    }
                } else {
                    StudioToolPalette(
                        vertical = false,
                        selectedTool = uiState.selectedTool,
                        strokeColor = uiState.strokeColor,
                        fillColor = uiState.fillColor,
                        hasSelection = uiState.selectedShapeId != null,
                        onSelectTool = viewModel::selectTool,
                        onOpenStyle = { activeSheet = ActiveInspectorSheet.STYLE },
                    )
                    VectorStageCanvas(
                        project = uiState.project,
                        currentFrame = uiState.currentFrame,
                        activeLayerId = uiState.activeLayerId,
                        selectedTool = uiState.selectedTool,
                        selectedShapeId = uiState.selectedShapeId,
                        strokeColor = uiState.strokeColor,
                        fillColor = uiState.fillColor,
                        strokeWidth = uiState.strokeWidth,
                        filledShape = uiState.filledShape,
                        isPlaying = uiState.isPlaying,
                        onTapSelect = viewModel::onStageTapSelect,
                        onTapErase = viewModel::onStageTapErase,
                        onAddShape = viewModel::addDrawnShape,
                        onDragSelectedDelta = viewModel::translateSelectedShape,
                        modifier = Modifier.weight(1f)
                    )
                }

                TimelineDock(
                    project = uiState.project,
                    currentFrame = uiState.currentFrame,
                    activeLayerId = uiState.activeLayerId,
                    isPlaying = uiState.isPlaying,
                    isLooping = uiState.isLooping,
                    currentAnchor = uiState.currentKeyframeAnchor,
                    onTogglePlay = viewModel::togglePlay,
                    onToggleLoop = viewModel::toggleLoop,
                    onStepFrame = viewModel::stepFrame,
                    onSeekFrame = viewModel::seekToFrame,
                    onSelectLayer = viewModel::selectLayer,
                    onToggleLayerVisible = viewModel::toggleLayerVisible,
                    onToggleLayerLock = viewModel::toggleLayerLocked,
                    onAddLayer = viewModel::addLayer,
                    onInsertKeyframe = viewModel::insertKeyframe,
                    onClearKeyframe = viewModel::clearKeyframeAtCursor,
                    onToggleTween = viewModel::toggleTweenOnCurrentAnchor,
                    onSelectEasing = viewModel::setEasingOnCurrentAnchor,
                )
            }
        }
    }

    when (activeSheet) {
        ActiveInspectorSheet.FILTERS -> {
            FiltersFxSheet(
                project = uiState.project,
                activeLayer = uiState.activeLayer,
                onSetStageFilter = viewModel::setStageFilter,
                onSetLayerFilter = viewModel::setLayerFilter,
                onSetDropShadow = viewModel::setDropShadow,
                onDismiss = { activeSheet = ActiveInspectorSheet.NONE }
            )
        }
        ActiveInspectorSheet.STYLE -> {
            StyleAndTransformSheet(
                strokeColor = uiState.strokeColor,
                fillColor = uiState.fillColor,
                strokeWidth = uiState.strokeWidth,
                filledShape = uiState.filledShape,
                selectedShape = uiState.selectedShape,
                onStrokeColor = viewModel::setStrokeColor,
                onFillColor = viewModel::setFillColor,
                onStrokeWidth = viewModel::setStrokeWidth,
                onToggleFilled = viewModel::setFilledShape,
                onUpdateSelectedShape = viewModel::updateSelectedShape,
                onBringToFront = viewModel::bringSelectedToFront,
                onDuplicateShape = viewModel::duplicateSelectedShape,
                onDeleteShape = viewModel::deleteSelectedShape,
                onDismiss = { activeSheet = ActiveInspectorSheet.NONE }
            )
        }
        ActiveInspectorSheet.LAYERS -> {
            LayerManagerSheet(
                layers = uiState.project.layers,
                activeLayerId = uiState.activeLayerId,
                onSelectLayer = viewModel::selectLayer,
                onAddLayer = viewModel::addLayer,
                onMoveOrder = viewModel::moveLayerOrder,
                onDeleteLayer = viewModel::deleteLayer,
                onDismiss = { activeSheet = ActiveInspectorSheet.NONE }
            )
        }
        ActiveInspectorSheet.SETTINGS -> {
            ProjectSettingsSheet(
                project = uiState.project,
                onApplySettings = viewModel::updateStageSettings,
                onExportCurrentFramePng = {
                    scope.launch {
                        val exported = exportFramePngAndShare(context, uiState)
                        if (!exported) {
                            snackbarHostState.showSnackbar("Unable to export frame PNG")
                        }
                    }
                },
                onExportHtml5Animation = {
                    scope.launch {
                        val exported = exportHtml5AndShare(context, uiState)
                        if (!exported) {
                            snackbarHostState.showSnackbar("Unable to export HTML5 animation")
                        }
                    }
                },
                onCopyHtml5Code = {
                    scope.launch {
                        val html = withContext(Dispatchers.Default) {
                            HtmlAnimationExporter.exportToHtml(uiState.project)
                        }
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        clipboard?.setPrimaryClip(ClipData.newPlainText("Venskiz HTML5 Animation", html))
                        snackbarHostState.showSnackbar("HTML5 animation code copied to clipboard")
                    }
                },
                onEnterTheatreMode = { viewModel.setTheatreMode(true) },
                onDismiss = { activeSheet = ActiveInspectorSheet.NONE }
            )
        }
        ActiveInspectorSheet.NONE -> Unit
    }
}

@Composable
private fun StudioTopBar(
    uiState: StudioUiState,
    onBack: () -> Unit,
    onSaveNow: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onToggleOnionSkin: () -> Unit,
    onOpenFilters: () -> Unit,
    onOpenLayers: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 3.dp,
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .safeDrawingPadding()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 4.dp)
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("studio_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back to scenes",
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = uiState.project.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(onClick = onSaveNow)
                        .testTag("cloud_save_pill")
                ) {
                    Icon(
                        imageVector = if (uiState.saveStatus == SaveStatus.SAVED) Icons.Filled.CloudDone else Icons.Filled.CloudUpload,
                        contentDescription = null,
                        tint = when (uiState.saveStatus) {
                            SaveStatus.SAVED -> MaterialTheme.colorScheme.secondary
                            SaveStatus.SAVING -> MaterialTheme.colorScheme.primary
                            SaveStatus.UNSAVED -> MaterialTheme.colorScheme.onSurfaceVariant
                            SaveStatus.ERROR -> MaterialTheme.colorScheme.error
                        },
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = when (uiState.saveStatus) {
                            SaveStatus.SAVED -> "Synced"
                            SaveStatus.SAVING -> "Syncing..."
                            SaveStatus.UNSAVED -> "Tap to sync"
                            SaveStatus.ERROR -> "Retry sync"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            IconButton(onClick = onUndo, enabled = uiState.canUndo) {
                Icon(
                    Icons.AutoMirrored.Filled.Undo,
                    contentDescription = "Undo",
                    tint = if (uiState.canUndo) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline
                )
            }
            IconButton(onClick = onRedo, enabled = uiState.canRedo) {
                Icon(
                    Icons.AutoMirrored.Filled.Redo,
                    contentDescription = "Redo",
                    tint = if (uiState.canRedo) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline
                )
            }
            IconButton(
                onClick = onToggleOnionSkin,
                modifier = Modifier.testTag("onion_skin_button")
            ) {
                Icon(
                    Icons.Filled.Visibility,
                    contentDescription = "Toggle onion skin",
                    tint = if (uiState.project.onionSkinEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = onOpenFilters,
                modifier = Modifier.testTag("open_filters_button")
            ) {
                val filterActive = uiState.project.stageFilterType != VectorFilterType.NONE ||
                    (uiState.activeLayer?.filterType ?: VectorFilterType.NONE) != VectorFilterType.NONE
                Icon(
                    Icons.Filled.AutoAwesome,
                    contentDescription = "Open visual filters",
                    tint = if (filterActive) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface
                )
            }
            IconButton(
                onClick = onOpenLayers,
                modifier = Modifier.testTag("open_layers_button")
            ) {
                Icon(
                    Icons.Filled.Layers,
                    contentDescription = "Manage layers",
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
            IconButton(
                onClick = onOpenSettings,
                modifier = Modifier.testTag("open_settings_button")
            ) {
                Icon(
                    Icons.Filled.Tune,
                    contentDescription = "Stage settings and export",
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun StudioToolPalette(
    vertical: Boolean,
    selectedTool: StudioTool,
    strokeColor: Long,
    fillColor: Long,
    hasSelection: Boolean,
    onSelectTool: (StudioTool) -> Unit,
    onOpenStyle: () -> Unit,
) {
    val tools = listOf(
        StudioTool.SELECT to Icons.Filled.NearMe,
        StudioTool.PEN to Icons.Filled.Brush,
        StudioTool.LINE to Icons.Filled.ShowChart,
        StudioTool.RECT to Icons.Filled.CropSquare,
        StudioTool.OVAL to Icons.Filled.Circle,
        StudioTool.STAR to Icons.Filled.Star,
        StudioTool.ERASER to Icons.Filled.AutoFixNormal,
    )

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = if (vertical) {
            Modifier
                .fillMaxHeight()
                .border(1.dp, MaterialTheme.colorScheme.outline)
        } else {
            Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outline)
        }
    ) {
        if (vertical) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(6.dp)
            ) {
                tools.forEach { (tool, icon) ->
                    ToolChipButton(
                        tool = tool,
                        icon = icon,
                        selected = selectedTool == tool,
                        onClick = { onSelectTool(tool) }
                    )
                }
                StyleColorButton(strokeColor, fillColor, hasSelection, onOpenStyle)
            }
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            ) {
                tools.forEach { (tool, icon) ->
                    ToolChipButton(
                        tool = tool,
                        icon = icon,
                        selected = selectedTool == tool,
                        onClick = { onSelectTool(tool) }
                    )
                }
                StyleColorButton(strokeColor, fillColor, hasSelection, onOpenStyle)
            }
        }
    }
}

@Composable
private fun ToolChipButton(
    tool: StudioTool,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .border(
                width = 1.dp,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.6f),
                shape = RoundedCornerShape(10.dp)
            )
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .testTag("tool_${tool.name.lowercase()}")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = tool.label,
                tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = tool.label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun StyleColorButton(
    strokeColor: Long,
    fillColor: Long,
    hasSelection: Boolean,
    onOpenStyle: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (hasSelection) MaterialTheme.colorScheme.secondary.copy(alpha = 0.2f)
        else MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .border(
                1.dp,
                if (hasSelection) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline,
                RoundedCornerShape(10.dp)
            )
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onOpenStyle)
            .testTag("open_style_button")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(Color(fillColor.toInt()))
                    .border(2.5.dp, Color(strokeColor.toInt()), CircleShape)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Icon(
                Icons.Filled.Palette,
                contentDescription = "Colors and transform",
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun TheatrePreviewScreen(
    uiState: StudioUiState,
    onTogglePlay: () -> Unit,
    onExit: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .safeDrawingPadding()
    ) {
        BoxWithConstraints(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
                .clickable(onClick = onTogglePlay)
        ) {
            val containerAspect = if (maxHeight.value > 0f) maxWidth.value / maxHeight.value else 16f / 9f
            val stageAspect = uiState.project.aspectRatio.ratio
            val stageMod = if (containerAspect > stageAspect) {
                Modifier
                    .fillMaxHeight()
                    .aspectRatio(stageAspect)
            } else {
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(stageAspect)
            }
            Canvas(modifier = stageMod) {
                drawIntoCanvas { canvas ->
                    VectorStageRenderer.renderProjectToNativeCanvas(
                        canvas = canvas.nativeCanvas,
                        width = size.width,
                        height = size.height,
                        project = uiState.project,
                        frameIndex = uiState.currentFrame,
                        showOnionSkin = false
                    )
                }
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(16.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onTogglePlay)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        if (uiState.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = "Play or pause",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onExit)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Filled.Close,
                        contentDescription = "Exit theatre preview",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

private suspend fun exportFramePngAndShare(
    context: Context,
    uiState: StudioUiState,
): Boolean = withContext(Dispatchers.IO) {
    try {
        val bitmap = VectorStageRenderer.renderFrameToBitmap(
            project = uiState.project,
            frameIndex = uiState.currentFrame,
            maxDimension = 1280
        )
        val exportsDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeTitle = uiState.project.title.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "venskiz" }
        val file = File(exportsDir, "${safeTitle}_f${uiState.currentFrame + 1}.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        withContext(Dispatchers.Main) {
            context.startActivity(
                Intent.createChooser(shareIntent, context.getString(R.string.share_frame_title))
            )
        }
        true
    } catch (_: Exception) {
        false
    }
}

private suspend fun exportHtml5AndShare(
    context: Context,
    uiState: StudioUiState,
): Boolean = withContext(Dispatchers.IO) {
    try {
        val html = HtmlAnimationExporter.exportToHtml(uiState.project)
        val exportsDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeTitle = uiState.project.title.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "venskiz" }
        val file = File(exportsDir, "${safeTitle}_animation.html")
        file.writeText(html, Charsets.UTF_8)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/html"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "${uiState.project.title} — Venskiz HTML5")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        withContext(Dispatchers.Main) {
            context.startActivity(
                Intent.createChooser(shareIntent, context.getString(R.string.share_html_title))
            )
        }
        true
    } catch (_: Exception) {
        false
    }
}

