package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.engine.VectorStageRenderer
import com.example.model.AnimationProject
import com.example.model.ShapeKind
import com.example.model.StudioTool
import com.example.model.VecPoint
import com.example.model.VectorShape

@Composable
fun VectorStageCanvas(
    project: AnimationProject,
    currentFrame: Int,
    activeLayerId: String,
    selectedTool: StudioTool,
    selectedShapeId: String?,
    strokeColor: Long,
    fillColor: Long,
    strokeWidth: Float,
    filledShape: Boolean,
    isPlaying: Boolean,
    onTapSelect: (VecPoint) -> Unit,
    onTapErase: (VecPoint) -> Unit,
    onAddShape: (ShapeKind, List<VecPoint>) -> Unit,
    onDragSelectedDelta: (dx: Float, dy: Float, recordUndo: Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val latestTool by rememberUpdatedState(selectedTool)
    val latestStrokeColor by rememberUpdatedState(strokeColor)
    val latestFillColor by rememberUpdatedState(fillColor)
    val latestStrokeWidth by rememberUpdatedState(strokeWidth)
    val latestFilled by rememberUpdatedState(filledShape)
    val latestIsPlaying by rememberUpdatedState(isPlaying)

    var draftShape by remember { mutableStateOf<VectorShape?>(null) }
    var dragStartNorm by remember { mutableStateOf<VecPoint?>(null) }
    var accumPoints by remember { mutableStateOf<List<VecPoint>>(emptyList()) }
    var dragStartedSelected by remember { mutableStateOf(false) }

    BoxWithConstraints(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(10.dp)
    ) {
        val containerAspect = if (maxHeight.value > 0f) maxWidth.value / maxHeight.value else 16f / 9f
        val stageAspect = project.aspectRatio.ratio
        val stageModifier = if (containerAspect > stageAspect) {
            Modifier
                .fillMaxHeight()
                .aspectRatio(stageAspect)
        } else {
            Modifier
                .fillMaxWidth()
                .aspectRatio(stageAspect)
        }

        val guideColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f)

        Box(
            modifier = stageModifier
                .clip(RoundedCornerShape(10.dp))
                .border(
                    width = 1.5.dp,
                    color = MaterialTheme.colorScheme.outline,
                    shape = RoundedCornerShape(10.dp)
                )
                .testTag("vector_stage_canvas")
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(activeLayerId, currentFrame) {
                        detectTapGestures { offset ->
                            if (latestIsPlaying) return@detectTapGestures
                            val norm = VecPoint(
                                x = (offset.x / size.width.toFloat()).coerceIn(0f, 1f),
                                y = (offset.y / size.height.toFloat()).coerceIn(0f, 1f)
                            )
                            when (latestTool) {
                                StudioTool.SELECT -> onTapSelect(norm)
                                StudioTool.ERASER -> onTapErase(norm)
                                else -> Unit
                            }
                        }
                    }
                    .pointerInput(activeLayerId, currentFrame) {
                        detectDragGestures(
                            onDragStart = { start ->
                                if (latestIsPlaying) return@detectDragGestures
                                val norm = VecPoint(
                                    x = (start.x / size.width.toFloat()).coerceIn(0f, 1f),
                                    y = (start.y / size.height.toFloat()).coerceIn(0f, 1f)
                                )
                                dragStartNorm = norm
                                when (latestTool) {
                                    StudioTool.SELECT -> {
                                        onTapSelect(norm)
                                        dragStartedSelected = true
                                    }
                                    StudioTool.PEN -> {
                                        accumPoints = listOf(norm)
                                        draftShape = VectorShape(
                                            id = "draft",
                                            kind = ShapeKind.PATH,
                                            points = accumPoints,
                                            fillColor = latestFillColor,
                                            strokeColor = latestStrokeColor,
                                            strokeWidth = latestStrokeWidth,
                                            filled = false
                                        )
                                    }
                                    StudioTool.LINE, StudioTool.RECT, StudioTool.OVAL, StudioTool.STAR -> {
                                        val kind = when (latestTool) {
                                            StudioTool.LINE -> ShapeKind.LINE
                                            StudioTool.RECT -> ShapeKind.RECT
                                            StudioTool.OVAL -> ShapeKind.OVAL
                                            else -> ShapeKind.STAR
                                        }
                                        draftShape = VectorShape(
                                            id = "draft",
                                            kind = kind,
                                            points = listOf(norm, norm),
                                            fillColor = latestFillColor,
                                            strokeColor = latestStrokeColor,
                                            strokeWidth = latestStrokeWidth,
                                            filled = kind != ShapeKind.LINE && latestFilled
                                        )
                                    }
                                    StudioTool.ERASER -> onTapErase(norm)
                                }
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                if (latestIsPlaying) return@detectDragGestures
                                val w = size.width.toFloat().coerceAtLeast(1f)
                                val h = size.height.toFloat().coerceAtLeast(1f)
                                val currNorm = VecPoint(
                                    x = (change.position.x / w).coerceIn(0f, 1f),
                                    y = (change.position.y / h).coerceIn(0f, 1f)
                                )
                                when (latestTool) {
                                    StudioTool.SELECT -> {
                                        onDragSelectedDelta(dragAmount.x / w, dragAmount.y / h, dragStartedSelected)
                                        dragStartedSelected = false
                                    }
                                    StudioTool.PEN -> {
                                        val last = accumPoints.lastOrNull()
                                        if (last == null || kotlin.math.hypot(currNorm.x - last.x, currNorm.y - last.y) > 0.004f) {
                                            accumPoints = accumPoints + currNorm
                                            draftShape = draftShape?.copy(points = accumPoints)
                                        }
                                    }
                                    StudioTool.LINE, StudioTool.RECT, StudioTool.OVAL, StudioTool.STAR -> {
                                        val start = dragStartNorm ?: currNorm
                                        draftShape = draftShape?.copy(points = listOf(start, currNorm))
                                    }
                                    StudioTool.ERASER -> onTapErase(currNorm)
                                }
                            },
                            onDragEnd = {
                                val finished = draftShape
                                if (finished != null && !latestIsPlaying) {
                                    onAddShape(finished.kind, finished.points)
                                }
                                draftShape = null
                                accumPoints = emptyList()
                                dragStartNorm = null
                                dragStartedSelected = false
                            },
                            onDragCancel = {
                                draftShape = null
                                accumPoints = emptyList()
                                dragStartNorm = null
                                dragStartedSelected = false
                            }
                        )
                    }
            ) {
                drawIntoCanvas { canvas ->
                    VectorStageRenderer.renderProjectToNativeCanvas(
                        canvas = canvas.nativeCanvas,
                        width = size.width,
                        height = size.height,
                        project = project,
                        frameIndex = currentFrame,
                        activeLayerId = activeLayerId,
                        selectedShapeId = if (isPlaying) null else selectedShapeId,
                        draftShape = draftShape,
                        showOnionSkin = !isPlaying
                    )
                }

                // Subtle rule-of-thirds stage guide when editing
                if (!isPlaying) {
                    val thirdW = size.width / 3f
                    val thirdH = size.height / 3f
                    drawLine(guideColor, Offset(thirdW, 0f), Offset(thirdW, size.height), strokeWidth = 1f)
                    drawLine(guideColor, Offset(thirdW * 2f, 0f), Offset(thirdW * 2f, size.height), strokeWidth = 1f)
                    drawLine(guideColor, Offset(0f, thirdH), Offset(size.width, thirdH), strokeWidth = 1f)
                    drawLine(guideColor, Offset(0f, thirdH * 2f), Offset(size.width, thirdH * 2f), strokeWidth = 1f)
                }
            }
        }
    }
}
