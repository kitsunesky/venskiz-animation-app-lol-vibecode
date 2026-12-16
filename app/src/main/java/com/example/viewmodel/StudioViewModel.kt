package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ProjectRepository
import com.example.engine.VectorAnimationEngine
import com.example.model.AnimationLayer
import com.example.model.AnimationProject
import com.example.model.EasingType
import com.example.model.KeyframeData
import com.example.model.ShapeKind
import com.example.model.StageAspectRatio
import com.example.model.StudioTool
import com.example.model.VecPoint
import com.example.model.VectorFilterType
import com.example.model.VectorShape
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.UUID

enum class SaveStatus {
    SAVED,
    UNSAVED,
    SAVING,
    ERROR,
}

data class StudioUiState(
    val project: AnimationProject,
    val currentFrame: Int = 0,
    val activeLayerId: String = project.layers.firstOrNull()?.id ?: "layer_1",
    val selectedTool: StudioTool = StudioTool.PEN,
    val selectedShapeId: String? = null,
    val strokeColor: Long = 0xFFFFFFFFL,
    val fillColor: Long = 0xFF38BDF8L,
    val strokeWidth: Float = 5f,
    val filledShape: Boolean = true,
    val isPlaying: Boolean = false,
    val isLooping: Boolean = true,
    val isTheatreMode: Boolean = false,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val saveStatus: SaveStatus = SaveStatus.SAVED,
    val statusBanner: String? = null,
) {
    val activeLayer: AnimationLayer?
        get() = project.layers.firstOrNull { it.id == activeLayerId }

    val selectedShape: VectorShape?
        get() {
            val id = selectedShapeId ?: return null
            val layer = activeLayer ?: return null
            return VectorAnimationEngine.evaluateLayerAtFrame(layer, currentFrame)
                .firstOrNull { it.id == id }
        }

    val currentKeyframeAnchor: KeyframeData?
        get() {
            val layer = activeLayer ?: return null
            return layer.keyframes.sortedBy { it.frameIndex }
                .lastOrNull { it.frameIndex <= currentFrame }
        }

    val isExactKeyframeAtCursor: Boolean
        get() = activeLayer?.keyframes?.any { it.frameIndex == currentFrame } == true
}

class StudioViewModel(
    private val repository: ProjectRepository,
    initialProject: AnimationProject,
) : ViewModel() {

    private val _uiState = MutableStateFlow(StudioUiState(project = initialProject))
    val uiState: StateFlow<StudioUiState> = _uiState.asStateFlow()

    private val undoStack = ArrayDeque<AnimationProject>()
    private val redoStack = ArrayDeque<AnimationProject>()
    private var playbackJob: Job? = null
    private var autoSaveJob: Job? = null

    fun clearBanner() {
        _uiState.update { it.copy(statusBanner = null) }
    }

    fun selectTool(tool: StudioTool) {
        _uiState.update {
            it.copy(
                selectedTool = tool,
                selectedShapeId = if (tool == StudioTool.SELECT) it.selectedShapeId else null
            )
        }
    }

    fun setStrokeColor(colorHex: Long) {
        _uiState.update { it.copy(strokeColor = colorHex) }
        updateSelectedShape { it.copy(strokeColor = colorHex) }
    }

    fun setFillColor(colorHex: Long) {
        _uiState.update { it.copy(fillColor = colorHex) }
        updateSelectedShape { it.copy(fillColor = colorHex) }
    }

    fun setStrokeWidth(width: Float) {
        val clamped = width.coerceIn(1f, 32f)
        _uiState.update { it.copy(strokeWidth = clamped) }
        updateSelectedShape { it.copy(strokeWidth = clamped) }
    }

    fun setFilledShape(filled: Boolean) {
        _uiState.update { it.copy(filledShape = filled) }
        updateSelectedShape { it.copy(filled = filled) }
    }

    fun seekToFrame(frame: Int) {
        val maxFrame = (_uiState.value.project.totalFrames - 1).coerceAtLeast(0)
        val clamped = frame.coerceIn(0, maxFrame)
        _uiState.update { it.copy(currentFrame = clamped, selectedShapeId = null) }
    }

    fun stepFrame(delta: Int) {
        pausePlayback()
        val state = _uiState.value
        val next = (state.currentFrame + delta).coerceIn(0, (state.project.totalFrames - 1).coerceAtLeast(0))
        _uiState.update { it.copy(currentFrame = next, selectedShapeId = null) }
    }

    fun togglePlay() {
        if (_uiState.value.isPlaying) {
            pausePlayback()
        } else {
            startPlayback()
        }
    }

    fun startPlayback() {
        if (playbackJob?.isActive == true) return
        _uiState.update { it.copy(isPlaying = true, selectedShapeId = null) }
        playbackJob = viewModelScope.launch {
            while (isActive) {
                val state = _uiState.value
                val fps = state.project.fps.coerceIn(1, 60)
                val frameMs = (1000L / fps).coerceAtLeast(16L)
                delay(frameMs)
                val latest = _uiState.value
                if (!latest.isPlaying) break
                val lastIdx = (latest.project.totalFrames - 1).coerceAtLeast(0)
                val nextFrame = latest.currentFrame + 1
                if (nextFrame > lastIdx) {
                    if (latest.isLooping) {
                        _uiState.update { it.copy(currentFrame = 0) }
                    } else {
                        _uiState.update { it.copy(isPlaying = false, currentFrame = lastIdx) }
                        break
                    }
                } else {
                    _uiState.update { it.copy(currentFrame = nextFrame) }
                }
            }
        }
    }

    fun pausePlayback() {
        playbackJob?.cancel()
        playbackJob = null
        _uiState.update { it.copy(isPlaying = false) }
    }

    fun toggleLoop() {
        _uiState.update { it.copy(isLooping = !it.isLooping) }
    }

    fun setTheatreMode(enabled: Boolean) {
        _uiState.update { it.copy(isTheatreMode = enabled, selectedShapeId = null) }
        if (enabled && !_uiState.value.isPlaying) {
            startPlayback()
        }
    }

    fun toggleOnionSkin() {
        mutateProject(recordUndo = false) { project ->
            project.copy(onionSkinEnabled = !project.onionSkinEnabled)
        }
    }

    fun onStageTapSelect(normalizedPoint: VecPoint) {
        val state = _uiState.value
        val layer = state.activeLayer ?: return
        val shapes = VectorAnimationEngine.evaluateLayerAtFrame(layer, state.currentFrame)
        val hit = VectorAnimationEngine.hitTestShape(shapes, normalizedPoint)
        _uiState.update { it.copy(selectedShapeId = hit?.id) }
    }

    fun onStageTapErase(normalizedPoint: VecPoint) {
        val state = _uiState.value
        val layer = state.activeLayer ?: return
        if (layer.locked) {
            _uiState.update { it.copy(statusBanner = "${layer.name} is locked") }
            return
        }
        val shapes = VectorAnimationEngine.evaluateLayerAtFrame(layer, state.currentFrame)
        val hit = VectorAnimationEngine.hitTestShape(shapes, normalizedPoint) ?: return
        mutateActiveFrameShapes { currentShapes ->
            currentShapes.filterNot { it.id == hit.id }
        }
        _uiState.update { it.copy(selectedShapeId = null) }
    }

    fun addDrawnShape(kind: ShapeKind, rawPoints: List<VecPoint>) {
        val state = _uiState.value
        val layer = state.activeLayer ?: return
        if (layer.locked) {
            _uiState.update { it.copy(statusBanner = "${layer.name} is locked") }
            return
        }
        val cleanPoints = if (kind == ShapeKind.PATH) {
            VectorAnimationEngine.simplifyStroke(rawPoints)
        } else {
            rawPoints
        }
        if (cleanPoints.isEmpty()) return

        val newShape = VectorShape(
            id = "shp_${UUID.randomUUID().toString().take(8)}",
            kind = kind,
            points = cleanPoints,
            fillColor = state.fillColor,
            strokeColor = state.strokeColor,
            strokeWidth = state.strokeWidth,
            filled = if (kind == ShapeKind.LINE || kind == ShapeKind.PATH) false else state.filledShape
        )
        mutateActiveFrameShapes { shapes -> shapes + newShape }
        if (state.selectedTool == StudioTool.SELECT) {
            _uiState.update { it.copy(selectedShapeId = newShape.id) }
        }
    }

    fun translateSelectedShape(dx: Float, dy: Float, recordUndo: Boolean) {
        val shapeId = _uiState.value.selectedShapeId ?: return
        val layer = _uiState.value.activeLayer ?: return
        if (layer.locked) return
        mutateActiveFrameShapes(recordUndo = recordUndo) { shapes ->
            shapes.map { s ->
                if (s.id == shapeId) s.copy(tx = s.tx + dx, ty = s.ty + dy) else s
            }
        }
    }

    fun updateSelectedShape(transform: (VectorShape) -> VectorShape) {
        val shapeId = _uiState.value.selectedShapeId ?: return
        val layer = _uiState.value.activeLayer ?: return
        if (layer.locked) return
        mutateActiveFrameShapes(recordUndo = true) { shapes ->
            shapes.map { s -> if (s.id == shapeId) transform(s) else s }
        }
    }

    fun deleteSelectedShape() {
        val shapeId = _uiState.value.selectedShapeId ?: return
        mutateActiveFrameShapes(recordUndo = true) { shapes ->
            shapes.filterNot { it.id == shapeId }
        }
        _uiState.update { it.copy(selectedShapeId = null) }
    }

    fun duplicateSelectedShape() {
        val shapeId = _uiState.value.selectedShapeId ?: return
        val newId = "shp_${UUID.randomUUID().toString().take(8)}"
        mutateActiveFrameShapes(recordUndo = true) { shapes ->
            val target = shapes.firstOrNull { it.id == shapeId } ?: return@mutateActiveFrameShapes shapes
            shapes + target.copy(id = newId, tx = target.tx + 0.04f, ty = target.ty + 0.04f)
        }
        _uiState.update { it.copy(selectedShapeId = newId) }
    }

    fun bringSelectedToFront() {
        val shapeId = _uiState.value.selectedShapeId ?: return
        mutateActiveFrameShapes(recordUndo = true) { shapes ->
            val target = shapes.firstOrNull { it.id == shapeId } ?: return@mutateActiveFrameShapes shapes
            shapes.filterNot { it.id == shapeId } + target
        }
    }

    fun insertKeyframe(blank: Boolean = false) {
        val state = _uiState.value
        val layer = state.activeLayer ?: return
        if (layer.locked) {
            _uiState.update { it.copy(statusBanner = "${layer.name} is locked") }
            return
        }
        val frame = state.currentFrame
        val existingExact = layer.keyframes.firstOrNull { it.frameIndex == frame }
        val targetFrame = if (existingExact != null && frame + 1 < state.project.totalFrames) {
            frame + 1
        } else {
            frame
        }
        val baseShapes = if (blank) {
            emptyList()
        } else {
            VectorAnimationEngine.evaluateLayerAtFrame(layer, targetFrame)
        }

        mutateProject(recordUndo = true) { project ->
            val updatedLayers = project.layers.map { l ->
                if (l.id != layer.id) l
                else {
                    val filtered = l.keyframes.filterNot { it.frameIndex == targetFrame }
                    val newKf = KeyframeData(
                        frameIndex = targetFrame,
                        tweenEnabled = false,
                        easing = EasingType.EASE_IN_OUT,
                        shapes = baseShapes
                    )
                    l.copy(keyframes = (filtered + newKf).sortedBy { it.frameIndex })
                }
            }
            project.copy(layers = updatedLayers)
        }
        _uiState.update { it.copy(currentFrame = targetFrame) }
    }

    fun clearKeyframeAtCursor() {
        val state = _uiState.value
        val layer = state.activeLayer ?: return
        if (state.currentFrame == 0) {
            // Clear shapes on frame 0 instead of removing frame 0
            mutateActiveFrameShapes(recordUndo = true) { emptyList() }
            return
        }
        if (layer.keyframes.none { it.frameIndex == state.currentFrame }) return
        mutateProject(recordUndo = true) { project ->
            val updatedLayers = project.layers.map { l ->
                if (l.id != layer.id) l
                else l.copy(keyframes = l.keyframes.filterNot { it.frameIndex == state.currentFrame })
            }
            project.copy(layers = updatedLayers)
        }
    }

    fun toggleTweenOnCurrentAnchor() {
        val state = _uiState.value
        val layer = state.activeLayer ?: return
        val anchor = state.currentKeyframeAnchor ?: return
        mutateProject(recordUndo = true) { project ->
            val updatedLayers = project.layers.map { l ->
                if (l.id != layer.id) l
                else l.copy(
                    keyframes = l.keyframes.map { kf ->
                        if (kf.frameIndex == anchor.frameIndex) {
                            kf.copy(tweenEnabled = !kf.tweenEnabled)
                        } else kf
                    }
                )
            }
            project.copy(layers = updatedLayers)
        }
    }

    fun setEasingOnCurrentAnchor(easing: EasingType) {
        val state = _uiState.value
        val layer = state.activeLayer ?: return
        val anchor = state.currentKeyframeAnchor ?: return
        mutateProject(recordUndo = true) { project ->
            val updatedLayers = project.layers.map { l ->
                if (l.id != layer.id) l
                else l.copy(
                    keyframes = l.keyframes.map { kf ->
                        if (kf.frameIndex == anchor.frameIndex) {
                            kf.copy(easing = easing, tweenEnabled = true)
                        } else kf
                    }
                )
            }
            project.copy(layers = updatedLayers)
        }
    }

    fun addLayer() {
        val currentCount = _uiState.value.project.layers.size
        if (currentCount >= 16) {
            _uiState.update { it.copy(statusBanner = "Maximum of 16 layers reached") }
            return
        }
        val newLayer = AnimationLayer(
            id = "layer_${UUID.randomUUID().toString().take(8)}",
            name = "Vector ${currentCount + 1}",
            keyframes = listOf(KeyframeData(frameIndex = 0))
        )
        mutateProject(recordUndo = true) { project ->
            project.copy(layers = project.layers + newLayer)
        }
        _uiState.update { it.copy(activeLayerId = newLayer.id, selectedShapeId = null) }
    }

    fun selectLayer(layerId: String) {
        _uiState.update { it.copy(activeLayerId = layerId, selectedShapeId = null) }
    }

    fun toggleLayerVisible(layerId: String) {
        mutateProject(recordUndo = true) { project ->
            project.copy(
                layers = project.layers.map { l ->
                    if (l.id == layerId) l.copy(visible = !l.visible) else l
                }
            )
        }
    }

    fun toggleLayerLocked(layerId: String) {
        mutateProject(recordUndo = true) { project ->
            project.copy(
                layers = project.layers.map { l ->
                    if (l.id == layerId) l.copy(locked = !l.locked) else l
                }
            )
        }
    }

    fun deleteLayer(layerId: String) {
        if (_uiState.value.project.layers.size <= 1) {
            _uiState.update { it.copy(statusBanner = "At least one layer is required") }
            return
        }
        mutateProject(recordUndo = true) { project ->
            project.copy(layers = project.layers.filterNot { it.id == layerId })
        }
        val fallbackId = _uiState.value.project.layers.first().id
        if (_uiState.value.activeLayerId == layerId) {
            _uiState.update { it.copy(activeLayerId = fallbackId, selectedShapeId = null) }
        }
    }

    fun moveLayerOrder(layerId: String, delta: Int) {
        val layers = _uiState.value.project.layers
        val idx = layers.indexOfFirst { it.id == layerId }
        val target = idx + delta
        if (idx < 0 || target !in layers.indices) return
        mutateProject(recordUndo = true) { project ->
            val mutable = project.layers.toMutableList()
            val item = mutable.removeAt(idx)
            mutable.add(target, item)
            project.copy(layers = mutable)
        }
    }

    fun setLayerFilter(layerId: String, filterType: VectorFilterType, intensity: Float) {
        mutateProject(recordUndo = true) { project ->
            project.copy(
                layers = project.layers.map { l ->
                    if (l.id == layerId) {
                        l.copy(filterType = filterType, filterIntensity = intensity.coerceIn(0f, 1f))
                    } else l
                }
            )
        }
    }

    fun setStageFilter(filterType: VectorFilterType, intensity: Float) {
        mutateProject(recordUndo = true) { project ->
            project.copy(
                stageFilterType = filterType,
                stageFilterIntensity = intensity.coerceIn(0f, 1f)
            )
        }
    }

    fun setDropShadow(enabled: Boolean) {
        mutateProject(recordUndo = true) { project ->
            project.copy(dropShadowEnabled = enabled)
        }
    }

    fun updateStageSettings(
        title: String,
        fps: Int,
        totalFrames: Int,
        aspectRatio: StageAspectRatio,
        backgroundColorHex: Long,
    ) {
        mutateProject(recordUndo = true) { project ->
            val clampedFrames = totalFrames.coerceIn(1, 240)
            val cleanedLayers = project.layers.map { layer ->
                val filteredKfs = layer.keyframes.filter { it.frameIndex < clampedFrames }
                    .ifEmpty { listOf(KeyframeData(0)) }
                layer.copy(keyframes = filteredKfs)
            }
            project.copy(
                title = title.trim().ifEmpty { "Untitled Scene" }.take(80),
                fps = fps.coerceIn(1, 60),
                totalFrames = clampedFrames,
                aspectRatio = aspectRatio,
                backgroundColorHex = backgroundColorHex,
                layers = cleanedLayers
            )
        }
        val maxFrame = (_uiState.value.project.totalFrames - 1).coerceAtLeast(0)
        if (_uiState.value.currentFrame > maxFrame) {
            _uiState.update { it.copy(currentFrame = maxFrame) }
        }
    }

    fun undo() {
        val prev = undoStack.removeLastOrNull() ?: return
        redoStack.addLast(_uiState.value.project)
        val validLayerId = prev.layers.firstOrNull { it.id == _uiState.value.activeLayerId }?.id
            ?: prev.layers.first().id
        _uiState.update {
            it.copy(
                project = prev,
                activeLayerId = validLayerId,
                selectedShapeId = null,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
                saveStatus = SaveStatus.UNSAVED
            )
        }
        scheduleAutoSave()
    }

    fun redo() {
        val next = redoStack.removeLastOrNull() ?: return
        undoStack.addLast(_uiState.value.project)
        val validLayerId = next.layers.firstOrNull { it.id == _uiState.value.activeLayerId }?.id
            ?: next.layers.first().id
        _uiState.update {
            it.copy(
                project = next,
                activeLayerId = validLayerId,
                selectedShapeId = null,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
                saveStatus = SaveStatus.UNSAVED
            )
        }
        scheduleAutoSave()
    }

    fun saveToCloudNow() {
        autoSaveJob?.cancel()
        viewModelScope.launch {
            performSave()
        }
    }

    private fun scheduleAutoSave() {
        autoSaveJob?.cancel()
        autoSaveJob = viewModelScope.launch {
            delay(1400L)
            performSave()
        }
    }

    private suspend fun performSave() {
        val project = _uiState.value.project
        if (project.id.isBlank()) return
        _uiState.update { it.copy(saveStatus = SaveStatus.SAVING) }
        repository.updateProject(project)
            .onSuccess {
                _uiState.update { it.copy(saveStatus = SaveStatus.SAVED) }
            }
            .onFailure { err ->
                _uiState.update {
                    it.copy(
                        saveStatus = SaveStatus.ERROR,
                        statusBanner = err.localizedMessage ?: "Cloud sync failed"
                    )
                }
            }
    }

    private fun mutateActiveFrameShapes(
        recordUndo: Boolean = true,
        transform: (List<VectorShape>) -> List<VectorShape>,
    ) {
        val state = _uiState.value
        val frame = state.currentFrame
        val layerId = state.activeLayerId
        mutateProject(recordUndo = recordUndo) { project ->
            val updatedLayers = project.layers.map { layer ->
                if (layer.id != layerId) layer
                else {
                    val currentShapes = VectorAnimationEngine.evaluateLayerAtFrame(layer, frame)
                    val newShapes = transform(currentShapes)
                    val existingKf = layer.keyframes.firstOrNull { it.frameIndex == frame }
                    val updatedKfs = if (existingKf != null) {
                        layer.keyframes.map { kf ->
                            if (kf.frameIndex == frame) kf.copy(shapes = newShapes) else kf
                        }
                    } else {
                        (layer.keyframes + KeyframeData(frameIndex = frame, shapes = newShapes))
                            .sortedBy { it.frameIndex }
                    }
                    layer.copy(keyframes = updatedKfs)
                }
            }
            project.copy(layers = updatedLayers)
        }
    }

    private fun mutateProject(
        recordUndo: Boolean,
        transform: (AnimationProject) -> AnimationProject,
    ) {
        val current = _uiState.value.project
        val updated = transform(current)
        if (updated == current) return

        if (recordUndo) {
            undoStack.addLast(current)
            if (undoStack.size > 30) undoStack.removeFirst()
            redoStack.clear()
        }

        _uiState.update {
            it.copy(
                project = updated,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
                saveStatus = SaveStatus.UNSAVED
            )
        }
        scheduleAutoSave()
    }

    override fun onCleared() {
        super.onCleared()
        playbackJob?.cancel()
        autoSaveJob?.cancel()
    }
}
