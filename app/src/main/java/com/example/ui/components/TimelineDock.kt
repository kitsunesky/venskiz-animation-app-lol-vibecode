package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AnimationLayer
import com.example.model.AnimationProject
import com.example.model.EasingType
import com.example.model.KeyframeData
import com.example.model.VectorFilterType

private val FRAME_CELL_WIDTH = 24.dp
private val LAYER_HEADER_WIDTH = 132.dp
private val LAYER_ROW_HEIGHT = 36.dp

@Composable
fun TimelineDock(
    project: AnimationProject,
    currentFrame: Int,
    activeLayerId: String,
    isPlaying: Boolean,
    isLooping: Boolean,
    currentAnchor: KeyframeData?,
    onTogglePlay: () -> Unit,
    onToggleLoop: () -> Unit,
    onStepFrame: (Int) -> Unit,
    onSeekFrame: (Int) -> Unit,
    onSelectLayer: (String) -> Unit,
    onToggleLayerVisible: (String) -> Unit,
    onToggleLayerLock: (String) -> Unit,
    onAddLayer: () -> Unit,
    onInsertKeyframe: (blank: Boolean) -> Unit,
    onClearKeyframe: () -> Unit,
    onToggleTween: () -> Unit,
    onSelectEasing: (EasingType) -> Unit,
    modifier: Modifier = Modifier,
) {
    val hScroll = rememberScrollState()
    val vScroll = rememberScrollState()
    val density = LocalDensity.current
    var showEasingMenu by remember { mutableStateOf(false) }

    // Keep playhead visible during playback
    LaunchedEffect(currentFrame, isPlaying) {
        if (isPlaying) {
            val px = with(density) { (currentFrame * FRAME_CELL_WIDTH.toPx()).toInt() }
            if (px < hScroll.value || px > hScroll.value + 400) {
                hScroll.animateScrollTo((px - 120).coerceAtLeast(0))
            }
        }
    }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 4.dp,
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Transport + Keyframe Action Bar
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                IconButton(
                    onClick = { onStepFrame(-1) },
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(
                        Icons.Filled.SkipPrevious,
                        contentDescription = "Previous frame",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }

                Surface(
                    shape = CircleShape,
                    color = if (isPlaying) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onTogglePlay)
                        .testTag("play_pause_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (isPlaying) "Pause animation" else "Play animation",
                            tint = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                }

                IconButton(
                    onClick = { onStepFrame(1) },
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(
                        Icons.Filled.SkipNext,
                        contentDescription = "Next frame",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }

                IconButton(
                    onClick = onToggleLoop,
                    modifier = Modifier.size(42.dp)
                ) {
                    Icon(
                        Icons.Filled.Repeat,
                        contentDescription = "Toggle loop playback",
                        tint = if (isLooping) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Frame Counter & Timecode Pill
                val seconds = currentFrame.toFloat() / project.fps.coerceAtLeast(1)
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.background,
                    modifier = Modifier.border(
                        1.dp,
                        MaterialTheme.colorScheme.outline,
                        RoundedCornerShape(8.dp)
                    )
                ) {
                    Text(
                        text = String.format("F%02d/%02d · %.2fs", currentFrame + 1, project.totalFrames, seconds),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                    )
                }

                Spacer(modifier = Modifier.width(4.dp))

                // Keyframe Actions
                TimelineActionPill(
                    icon = Icons.Filled.FiberManualRecord,
                    label = "+Keyframe",
                    tint = MaterialTheme.colorScheme.tertiary,
                    onClick = { onInsertKeyframe(false) },
                    modifier = Modifier.testTag("insert_keyframe_button")
                )

                TimelineActionPill(
                    icon = Icons.Filled.RadioButtonUnchecked,
                    label = "+Blank",
                    tint = MaterialTheme.colorScheme.onSurface,
                    onClick = { onInsertKeyframe(true) },
                    modifier = Modifier.testTag("insert_blank_keyframe_button")
                )

                TimelineActionPill(
                    icon = Icons.Filled.DeleteSweep,
                    label = "Clear",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    onClick = onClearKeyframe,
                    modifier = Modifier.testTag("clear_keyframe_button")
                )

                // Tween Toggle + Easing
                val tweenActive = currentAnchor?.tweenEnabled == true
                TimelineActionPill(
                    icon = Icons.Filled.Timeline,
                    label = if (tweenActive) "Tween ON" else "Tween",
                    tint = if (tweenActive) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                    highlighted = tweenActive,
                    onClick = onToggleTween,
                    modifier = Modifier.testTag("toggle_tween_button")
                )

                Box {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { showEasingMenu = true }
                            .testTag("easing_selector_button")
                    ) {
                        Text(
                            text = currentAnchor?.easing?.displayName ?: "Ease In-Out",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (tweenActive) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                        )
                    }
                    DropdownMenu(
                        expanded = showEasingMenu,
                        onDismissRequest = { showEasingMenu = false }
                    ) {
                        EasingType.entries.forEach { easing ->
                            DropdownMenuItem(
                                text = { Text(easing.displayName) },
                                onClick = {
                                    onSelectEasing(easing)
                                    showEasingMenu = false
                                }
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline)

            // Timeline Ruler Row
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(28.dp)
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .width(LAYER_HEADER_WIDTH)
                        .fillMaxHeight()
                        .padding(horizontal = 8.dp)
                ) {
                    Text(
                        text = "LAYERS",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(onClick = onAddLayer)
                            .testTag("add_layer_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Icon(
                                Icons.Filled.Add,
                                contentDescription = "Add layer",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Layer",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.outline)
                )

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .horizontalScroll(hScroll)
                ) {
                    for (frame in 0 until project.totalFrames) {
                        val isPlayhead = frame == currentFrame
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .width(FRAME_CELL_WIDTH)
                                .fillMaxHeight()
                                .background(
                                    if (isPlayhead) MaterialTheme.colorScheme.tertiary.copy(alpha = 0.25f)
                                    else Color.Transparent
                                )
                                .clickable { onSeekFrame(frame) }
                        ) {
                            if (isPlayhead) {
                                Box(
                                    modifier = Modifier
                                        .width(2.dp)
                                        .fillMaxHeight()
                                        .background(MaterialTheme.colorScheme.tertiary)
                                )
                            }
                            if (frame == 0 || (frame + 1) % 5 == 0) {
                                Text(
                                    text = "${frame + 1}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isPlayhead) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline)

            // Layers + Frame Cells
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(116.dp)
                    .verticalScroll(vScroll)
            ) {
                project.layers.asReversed().forEach { layer ->
                    LayerTimelineRow(
                        layer = layer,
                        totalFrames = project.totalFrames,
                        currentFrame = currentFrame,
                        isActive = layer.id == activeLayerId,
                        hScroll = hScroll,
                        onSelectLayer = { onSelectLayer(layer.id) },
                        onToggleVisible = { onToggleLayerVisible(layer.id) },
                        onToggleLock = { onToggleLayerLock(layer.id) },
                        onTapCell = { frame ->
                            onSelectLayer(layer.id)
                            onSeekFrame(frame)
                        }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        }
    }
}

@Composable
private fun LayerTimelineRow(
    layer: AnimationLayer,
    totalFrames: Int,
    currentFrame: Int,
    isActive: Boolean,
    hScroll: androidx.compose.foundation.ScrollState,
    onSelectLayer: () -> Unit,
    onToggleVisible: () -> Unit,
    onToggleLock: () -> Unit,
    onTapCell: (Int) -> Unit,
) {
    val keyframeMap = remember(layer.keyframes) {
        layer.keyframes.associateBy { it.frameIndex }
    }
    val sortedKeyframes = remember(layer.keyframes) {
        layer.keyframes.sortedBy { it.frameIndex }
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .height(LAYER_ROW_HEIGHT)
            .background(
                if (isActive) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                else MaterialTheme.colorScheme.surface
            )
    ) {
        // Sticky Layer Header
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .width(LAYER_HEADER_WIDTH)
                .fillMaxHeight()
                .clickable(onClick = onSelectLayer)
                .padding(horizontal = 6.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = layer.name,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (layer.filterType != VectorFilterType.NONE) {
                    Text(
                        text = layer.filterType.shortTag,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
            IconButton(
                onClick = onToggleVisible,
                modifier = Modifier.size(30.dp)
            ) {
                Icon(
                    imageVector = if (layer.visible) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                    contentDescription = "Toggle layer visibility",
                    tint = if (layer.visible) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.outline,
                    modifier = Modifier.size(15.dp)
                )
            }
            IconButton(
                onClick = onToggleLock,
                modifier = Modifier.size(30.dp)
            ) {
                Icon(
                    imageVector = if (layer.locked) Icons.Filled.Lock else Icons.Filled.LockOpen,
                    contentDescription = "Toggle layer lock",
                    tint = if (layer.locked) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.size(15.dp)
                )
            }
        }

        Box(
            modifier = Modifier
                .width(1.dp)
                .fillMaxHeight()
                .background(MaterialTheme.colorScheme.outline)
        )

        // Frame Grid Cells
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .horizontalScroll(hScroll)
        ) {
            for (frame in 0 until totalFrames) {
                val kf = keyframeMap[frame]
                val prevAnchor = sortedKeyframes.lastOrNull { it.frameIndex <= frame }
                val nextAnchor = sortedKeyframes.firstOrNull { it.frameIndex > frame }
                val inTweenSpan = prevAnchor != null && prevAnchor.tweenEnabled && nextAnchor != null && frame > prevAnchor.frameIndex
                val isPlayhead = frame == currentFrame

                val cellBg = when {
                    isPlayhead -> MaterialTheme.colorScheme.tertiary.copy(alpha = 0.16f)
                    inTweenSpan -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f)
                    kf != null -> MaterialTheme.colorScheme.surfaceContainerHigh
                    frame % 5 == 0 -> MaterialTheme.colorScheme.surfaceContainerLow
                    else -> Color.Transparent
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .width(FRAME_CELL_WIDTH)
                        .fillMaxHeight()
                        .background(cellBg)
                        .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        .clickable { onTapCell(frame) }
                ) {
                    if (isPlayhead) {
                        Box(
                            modifier = Modifier
                                .width(1.5.dp)
                                .fillMaxHeight()
                                .background(MaterialTheme.colorScheme.tertiary.copy(alpha = 0.7f))
                        )
                    }
                    when {
                        kf != null && kf.shapes.isNotEmpty() -> {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (kf.tweenEnabled) MaterialTheme.colorScheme.secondary
                                        else MaterialTheme.colorScheme.onSurface
                                    )
                            )
                        }
                        kf != null -> {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .border(1.5.dp, MaterialTheme.colorScheme.onSurfaceVariant, CircleShape)
                            )
                        }
                        inTweenSpan -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(2.dp)
                                    .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.65f))
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TimelineActionPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (highlighted) tint.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .border(
                width = 1.dp,
                color = if (highlighted) tint else MaterialTheme.colorScheme.outline.copy(alpha = 0.6f),
                shape = RoundedCornerShape(8.dp)
            )
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp)
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(14.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (highlighted) tint else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
