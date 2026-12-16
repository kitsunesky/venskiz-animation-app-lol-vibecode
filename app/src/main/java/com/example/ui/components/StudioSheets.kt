package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FlipToFront
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Theaters
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.AnimationLayer
import com.example.model.AnimationProject
import com.example.model.StageAspectRatio
import com.example.model.VectorFilterType
import com.example.model.VectorShape

val STUDIO_COLOR_PALETTE = listOf(
    0xFFFFFFFFL,
    0xFF38BDF8L,
    0xFF0EA5E9L,
    0xFF34D399L,
    0xFFFBBF24L,
    0xFFFB7185L,
    0xFFA78BFAL,
    0xFFF97316L,
    0xFF1E3A5FL,
    0xFF0F172AL,
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FiltersFxSheet(
    project: AnimationProject,
    activeLayer: AnimationLayer?,
    onSetStageFilter: (VectorFilterType, Float) -> Unit,
    onSetLayerFilter: (String, VectorFilterType, Float) -> Unit,
    onSetDropShadow: (Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    var editingStage by remember { mutableStateOf(true) }

    val currentFilter = if (editingStage || activeLayer == null) {
        project.stageFilterType
    } else {
        activeLayer.filterType
    }
    val currentIntensity = if (editingStage || activeLayer == null) {
        project.stageFilterIntensity
    } else {
        activeLayer.filterIntensity
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .padding(bottom = 28.dp)
                .testTag("filters_sheet")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("Visual Filters & FX", style = MaterialTheme.typography.titleLarge)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = editingStage,
                    onClick = { editingStage = true },
                    label = { Text("Stage Master FX") },
                    modifier = Modifier.testTag("filter_scope_stage")
                )
                if (activeLayer != null) {
                    FilterChip(
                        selected = !editingStage,
                        onClick = { editingStage = false },
                        label = { Text("Layer: ${activeLayer.name}") },
                        modifier = Modifier.testTag("filter_scope_layer")
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                VectorFilterType.entries.forEach { filter ->
                    FilterChip(
                        selected = currentFilter == filter,
                        onClick = {
                            if (editingStage || activeLayer == null) {
                                onSetStageFilter(filter, currentIntensity.coerceAtLeast(0.45f))
                            } else {
                                onSetLayerFilter(activeLayer.id, filter, currentIntensity.coerceAtLeast(0.5f))
                            }
                        },
                        label = { Text(filter.displayName) },
                        modifier = Modifier.testTag("filter_chip_${filter.name.lowercase()}")
                    )
                }
            }

            Column {
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Filter Intensity", style = MaterialTheme.typography.labelLarge)
                    Text(
                        "${(currentIntensity * 100).toInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Slider(
                    value = currentIntensity,
                    onValueChange = { value ->
                        if (editingStage || activeLayer == null) {
                            onSetStageFilter(currentFilter, value)
                        } else {
                            onSetLayerFilter(activeLayer.id, currentFilter, value)
                        }
                    },
                    valueRange = 0f..1f
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline)

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Stage Drop Shadow", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Adds soft depth shadows beneath vector shapes",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = project.dropShadowEnabled,
                    onCheckedChange = onSetDropShadow,
                    modifier = Modifier.testTag("drop_shadow_switch")
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StyleAndTransformSheet(
    strokeColor: Long,
    fillColor: Long,
    strokeWidth: Float,
    filledShape: Boolean,
    selectedShape: VectorShape?,
    onStrokeColor: (Long) -> Unit,
    onFillColor: (Long) -> Unit,
    onStrokeWidth: (Float) -> Unit,
    onToggleFilled: (Boolean) -> Unit,
    onUpdateSelectedShape: ((VectorShape) -> VectorShape) -> Unit,
    onBringToFront: () -> Unit,
    onDuplicateShape: () -> Unit,
    onDeleteShape: () -> Unit,
    onDismiss: () -> Unit,
) {
    val activeStroke = selectedShape?.strokeColor ?: strokeColor
    val activeFill = selectedShape?.fillColor ?: fillColor
    val activeWidth = selectedShape?.strokeWidth ?: strokeWidth
    val activeFilled = selectedShape?.filled ?: filledShape

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .padding(bottom = 28.dp)
                .testTag("style_inspector_sheet")
        ) {
            Text(
                text = if (selectedShape != null) "Selected Shape Properties" else "Brush & Shape Style",
                style = MaterialTheme.typography.titleLarge
            )

            Text("Stroke Color", style = MaterialTheme.typography.labelLarge)
            ColorSwatchRow(selectedHex = activeStroke, onSelect = onStrokeColor)

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Fill Interior", style = MaterialTheme.typography.labelLarge)
                Switch(checked = activeFilled, onCheckedChange = onToggleFilled)
            }

            if (activeFilled) {
                Text("Fill Color", style = MaterialTheme.typography.labelLarge)
                ColorSwatchRow(selectedHex = activeFill, onSelect = onFillColor)
            }

            Column {
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Stroke Weight", style = MaterialTheme.typography.labelLarge)
                    Text("${activeWidth.toInt()} px", style = MaterialTheme.typography.labelSmall)
                }
                Slider(
                    value = activeWidth,
                    onValueChange = onStrokeWidth,
                    valueRange = 1f..28f
                )
            }

            if (selectedShape != null) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                Text("Transform & Keyframe Pose", style = MaterialTheme.typography.titleMedium)

                Column {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Rotation", style = MaterialTheme.typography.labelMedium)
                        Text("${selectedShape.rotationDeg.toInt()}°", style = MaterialTheme.typography.labelSmall)
                    }
                    Slider(
                        value = selectedShape.rotationDeg,
                        onValueChange = { deg -> onUpdateSelectedShape { it.copy(rotationDeg = deg) } },
                        valueRange = -180f..180f
                    )
                }

                Column {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Scale", style = MaterialTheme.typography.labelMedium)
                        Text(String.format("%.2fx", selectedShape.scaleX), style = MaterialTheme.typography.labelSmall)
                    }
                    Slider(
                        value = selectedShape.scaleX,
                        onValueChange = { sc -> onUpdateSelectedShape { it.copy(scaleX = sc, scaleY = sc) } },
                        valueRange = 0.25f..2.5f
                    )
                }

                Column {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Opacity", style = MaterialTheme.typography.labelMedium)
                        Text("${(selectedShape.alpha * 100).toInt()}%", style = MaterialTheme.typography.labelSmall)
                    }
                    Slider(
                        value = selectedShape.alpha,
                        onValueChange = { a -> onUpdateSelectedShape { it.copy(alpha = a) } },
                        valueRange = 0.05f..1f
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onBringToFront, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Filled.FlipToFront, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Front")
                    }
                    OutlinedButton(onClick = onDuplicateShape, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Clone")
                    }
                    OutlinedButton(onClick = onDeleteShape, modifier = Modifier.weight(1f)) {
                        Icon(
                            Icons.Filled.Delete,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Delete", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LayerManagerSheet(
    layers: List<AnimationLayer>,
    activeLayerId: String,
    onSelectLayer: (String) -> Unit,
    onAddLayer: () -> Unit,
    onMoveOrder: (String, Int) -> Unit,
    onDeleteLayer: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .padding(bottom = 28.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Layer Stack (${layers.size}/16)", style = MaterialTheme.typography.titleLarge)
                Button(onClick = onAddLayer) {
                    Text("+ Add Layer")
                }
            }

            layers.asReversed().forEach { layer ->
                val isSelected = layer.id == activeLayerId
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                    else MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            1.dp,
                            if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                            RoundedCornerShape(12.dp)
                        )
                        .clickable { onSelectLayer(layer.id) }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(layer.name, style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${layer.keyframes.size} keyframes · ${layer.filterType.displayName}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { onMoveOrder(layer.id, 1) }) {
                            Icon(Icons.Filled.ArrowUpward, contentDescription = "Move layer up")
                        }
                        IconButton(onClick = { onMoveOrder(layer.id, -1) }) {
                            Icon(Icons.Filled.ArrowDownward, contentDescription = "Move layer down")
                        }
                        if (layers.size > 1) {
                            IconButton(onClick = { onDeleteLayer(layer.id) }) {
                                Icon(
                                    Icons.Filled.Delete,
                                    contentDescription = "Delete layer",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProjectSettingsSheet(
    project: AnimationProject,
    onApplySettings: (title: String, fps: Int, totalFrames: Int, ratio: StageAspectRatio, bgHex: Long) -> Unit,
    onExportCurrentFramePng: () -> Unit,
    onExportHtml5Animation: () -> Unit,
    onCopyHtml5Code: () -> Unit,
    onEnterTheatreMode: () -> Unit,
    onDismiss: () -> Unit,
) {
    var title by remember(project) { mutableStateOf(project.title) }
    var fps by remember(project) { mutableIntStateOf(project.fps) }
    var totalFrames by remember(project) { mutableIntStateOf(project.totalFrames) }
    var ratio by remember(project) { mutableStateOf(project.aspectRatio) }
    var bgHex by remember(project) { mutableLongStateOf(project.backgroundColorHex) }

    val bgOptions = listOf(0xFF0E1A2BL, 0xFF090D16L, 0xFF1E293BL, 0xFFF8FAFC)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .padding(bottom = 28.dp)
        ) {
            Text("Stage & Publish Settings", style = MaterialTheme.typography.titleLarge)

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = {
                        onDismiss()
                        onEnterTheatreMode()
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.Theaters, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Theatre Preview")
                }
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onExportCurrentFramePng()
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Export PNG")
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = {
                        onDismiss()
                        onExportHtml5Animation()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("export_html5_button")
                ) {
                    Icon(Icons.Filled.Code, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Export HTML5")
                }
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onCopyHtml5Code()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("copy_html5_button")
                ) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Copy HTML")
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline)

            OutlinedTextField(
                value = title,
                onValueChange = { title = it.take(80) },
                label = { Text("Scene Title") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Text("FPS ($fps fps)", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(12, 24, 30, 60).forEach { opt ->
                    FilterChip(
                        selected = fps == opt,
                        onClick = { fps = opt },
                        label = { Text("${opt}fps") }
                    )
                }
            }

            Text("Total Frames ($totalFrames)", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(24, 48, 72, 120, 180).forEach { opt ->
                    FilterChip(
                        selected = totalFrames == opt,
                        onClick = { totalFrames = opt },
                        label = { Text("${opt}f") }
                    )
                }
            }

            Text("Stage Aspect Ratio", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StageAspectRatio.entries.forEach { opt ->
                    FilterChip(
                        selected = ratio == opt,
                        onClick = { ratio = opt },
                        label = { Text(opt.label) }
                    )
                }
            }

            Text("Stage Backdrop", style = MaterialTheme.typography.labelLarge)
            ColorSwatchRow(selectedHex = bgHex, onSelect = { bgHex = it }, swatches = bgOptions)

            Row(
                horizontalArrangement = Arrangement.End,
                modifier = Modifier.fillMaxWidth()
            ) {
                TextButton(onClick = onDismiss) { Text("Close") }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = {
                        onApplySettings(title, fps, totalFrames, ratio, bgHex)
                        onDismiss()
                    }
                ) {
                    Text("Apply Changes")
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColorSwatchRow(
    selectedHex: Long,
    onSelect: (Long) -> Unit,
    swatches: List<Long> = STUDIO_COLOR_PALETTE,
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        swatches.forEach { hex ->
            val selected = selectedHex == hex
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(Color(hex.toInt()))
                    .border(
                        width = if (selected) 3.dp else 1.dp,
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                        shape = CircleShape
                    )
                    .clickable { onSelect(hex) }
            )
        }
    }
}
