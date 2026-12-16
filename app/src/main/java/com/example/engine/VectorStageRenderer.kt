package com.example.engine

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.example.model.AnimationLayer
import com.example.model.AnimationProject
import com.example.model.ShapeKind
import com.example.model.VectorFilterType
import com.example.model.VectorShape
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

object VectorStageRenderer {

    fun renderProjectToNativeCanvas(
        canvas: Canvas,
        width: Float,
        height: Float,
        project: AnimationProject,
        frameIndex: Int,
        activeLayerId: String? = null,
        selectedShapeId: String? = null,
        draftShape: VectorShape? = null,
        showOnionSkin: Boolean = false,
    ) {
        if (width <= 1f || height <= 1f) return

        // Stage background with stage color-matrix tint if applicable
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = project.backgroundColorHex.toInt()
            style = Paint.Style.FILL
            colorFilter = buildColorFilter(project.stageFilterType, project.stageFilterIntensity)
        }
        canvas.drawRect(0f, 0f, width, height, bgPaint)

        // Onion Skin Ghosts (only when editing, not in clean theatre playback)
        if (showOnionSkin && project.onionSkinEnabled && activeLayerId != null) {
            val activeLayer = project.layers.firstOrNull { it.id == activeLayerId }
            if (activeLayer != null && activeLayer.visible) {
                val onion = VectorAnimationEngine.getOnionSkinSnapshots(activeLayer, frameIndex)
                onion.previousShapes.forEach { ghost ->
                    drawShape(
                        canvas = canvas,
                        shape = ghost.copy(
                            fillColor = 0x5538BDF8L,
                            strokeColor = 0xAA38BDF8L,
                            alpha = 0.35f
                        ),
                        stageW = width,
                        stageH = height,
                        filterType = VectorFilterType.NONE,
                        filterIntensity = 0f,
                        dropShadow = false
                    )
                }
                onion.nextShapes.forEach { ghost ->
                    drawShape(
                        canvas = canvas,
                        shape = ghost.copy(
                            fillColor = 0x55FB7185L,
                            strokeColor = 0xAAFB7185L,
                            alpha = 0.32f
                        ),
                        stageW = width,
                        stageH = height,
                        filterType = VectorFilterType.NONE,
                        filterIntensity = 0f,
                        dropShadow = false
                    )
                }
            }
        }

        // Render visible layers bottom-to-top
        for (layer in project.layers) {
            if (!layer.visible) continue
            val resolvedFilter = resolveEffectiveFilter(layer, project)
            val resolvedIntensity = resolveEffectiveIntensity(layer, project)
            val shapes = VectorAnimationEngine.evaluateLayerAtFrame(layer, frameIndex)
            for (shape in shapes) {
                drawShape(
                    canvas = canvas,
                    shape = shape,
                    stageW = width,
                    stageH = height,
                    filterType = resolvedFilter,
                    filterIntensity = resolvedIntensity,
                    dropShadow = project.dropShadowEnabled
                )
            }
            if (layer.id == activeLayerId && draftShape != null) {
                drawShape(
                    canvas = canvas,
                    shape = draftShape,
                    stageW = width,
                    stageH = height,
                    filterType = resolvedFilter,
                    filterIntensity = resolvedIntensity,
                    dropShadow = project.dropShadowEnabled
                )
            }
        }

        // Draw selection bounding box on active layer's selected shape
        if (selectedShapeId != null && activeLayerId != null) {
            val layer = project.layers.firstOrNull { it.id == activeLayerId }
            val selected = layer?.let {
                VectorAnimationEngine.evaluateLayerAtFrame(it, frameIndex).firstOrNull { s -> s.id == selectedShapeId }
            }
            if (selected != null) {
                drawSelectionOverlay(canvas, selected, width, height)
            }
        }
    }

    fun renderFrameToBitmap(
        project: AnimationProject,
        frameIndex: Int,
        maxDimension: Int = 1080,
    ): Bitmap {
        val aspect = project.aspectRatio.ratio
        val (w, h) = if (aspect >= 1f) {
            maxDimension to (maxDimension / aspect).toInt().coerceAtLeast(64)
        } else {
            (maxDimension * aspect).toInt().coerceAtLeast(64) to maxDimension
        }
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        renderProjectToNativeCanvas(
            canvas = canvas,
            width = w.toFloat(),
            height = h.toFloat(),
            project = project,
            frameIndex = frameIndex,
            showOnionSkin = false
        )
        return bitmap
    }

    private fun resolveEffectiveFilter(layer: AnimationLayer, project: AnimationProject): VectorFilterType {
        return if (layer.filterType != VectorFilterType.NONE) layer.filterType else project.stageFilterType
    }

    private fun resolveEffectiveIntensity(layer: AnimationLayer, project: AnimationProject): Float {
        return if (layer.filterType != VectorFilterType.NONE) layer.filterIntensity else project.stageFilterIntensity
    }

    private fun drawShape(
        canvas: Canvas,
        shape: VectorShape,
        stageW: Float,
        stageH: Float,
        filterType: VectorFilterType,
        filterIntensity: Float,
        dropShadow: Boolean,
    ) {
        if (shape.points.isEmpty() || shape.alpha <= 0.01f) return

        val path = buildNativePath(shape, stageW, stageH)
        val bounds = VectorAnimationEngine.shapeBounds(shape)
        val rawCx = (shape.points.minOf { it.x } + shape.points.maxOf { it.x }) * 0.5f * stageW
        val rawCy = (shape.points.minOf { it.y } + shape.points.maxOf { it.y }) * 0.5f * stageH

        canvas.save()
        canvas.translate(shape.tx * stageW, shape.ty * stageH)
        canvas.translate(rawCx, rawCy)
        canvas.rotate(shape.rotationDeg)
        canvas.scale(shape.scaleX, shape.scaleY)
        canvas.translate(-rawCx, -rawCy)

        val alphaByte = (shape.alpha.coerceIn(0f, 1f) * 255f).toInt()
        val colorFilter = buildColorFilter(filterType, filterIntensity)
        val scaleFactor = min(stageW, stageH) / 540f

        // Optional drop shadow pass
        if (dropShadow) {
            val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0x66000000
                alpha = (alphaByte * 0.45f).toInt()
                style = if (shape.filled && shape.kind != ShapeKind.LINE) Paint.Style.FILL_AND_STROKE else Paint.Style.STROKE
                strokeWidth = max(2f, shape.strokeWidth * scaleFactor)
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
                maskFilter = BlurMaskFilter(max(2f, 10f * scaleFactor), BlurMaskFilter.Blur.NORMAL)
            }
            canvas.save()
            canvas.translate(4f * scaleFactor, 7f * scaleFactor)
            canvas.drawPath(path, shadowPaint)
            canvas.restore()
        }

        // Glow outer bloom pass
        if (filterType == VectorFilterType.GLOW && filterIntensity > 0.04f) {
            val glowRadius = max(2f, (6f + 24f * filterIntensity) * scaleFactor)
            val glowColor = if (shape.filled && (shape.fillColor ushr 24) > 0) shape.fillColor else shape.strokeColor
            val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = glowColor.toInt()
                alpha = (alphaByte * (0.45f + 0.45f * filterIntensity)).toInt().coerceIn(0, 255)
                style = if (shape.filled && shape.kind != ShapeKind.LINE) Paint.Style.FILL_AND_STROKE else Paint.Style.STROKE
                strokeWidth = max(2f, (shape.strokeWidth + 6f * filterIntensity) * scaleFactor)
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
                maskFilter = BlurMaskFilter(glowRadius, BlurMaskFilter.Blur.OUTER)
                this.colorFilter = colorFilter
            }
            canvas.drawPath(path, glowPaint)
        }

        val blurMask = if (filterType == VectorFilterType.BLUR && filterIntensity > 0.04f) {
            BlurMaskFilter(max(1f, 22f * filterIntensity * scaleFactor), BlurMaskFilter.Blur.NORMAL)
        } else {
            null
        }

        // Fill pass
        if (shape.filled && shape.kind != ShapeKind.LINE && ((shape.fillColor ushr 24) and 0xFF) > 0) {
            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = shape.fillColor.toInt()
                val origAlpha = ((shape.fillColor ushr 24) and 0xFF).toInt()
                alpha = ((origAlpha * alphaByte) / 255).coerceIn(0, 255)
                style = Paint.Style.FILL
                this.colorFilter = colorFilter
                maskFilter = blurMask
            }
            canvas.drawPath(path, fillPaint)
        }

        // Stroke pass
        if (shape.strokeWidth > 0.2f && ((shape.strokeColor ushr 24) and 0xFF) > 0) {
            val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = shape.strokeColor.toInt()
                val origAlpha = ((shape.strokeColor ushr 24) and 0xFF).toInt()
                alpha = ((origAlpha * alphaByte) / 255).coerceIn(0, 255)
                style = Paint.Style.STROKE
                strokeWidth = max(1f, shape.strokeWidth * scaleFactor)
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
                this.colorFilter = colorFilter
                maskFilter = blurMask
            }
            canvas.drawPath(path, strokePaint)
        }

        canvas.restore()
    }

    private fun buildNativePath(shape: VectorShape, w: Float, h: Float): Path {
        val path = Path()
        val pts = shape.points
        when (shape.kind) {
            ShapeKind.LINE -> {
                if (pts.size >= 2) {
                    path.moveTo(pts.first().x * w, pts.first().y * h)
                    path.lineTo(pts.last().x * w, pts.last().y * h)
                }
            }
            ShapeKind.RECT -> {
                if (pts.size >= 2) {
                    val left = min(pts[0].x, pts[1].x) * w
                    val top = min(pts[0].y, pts[1].y) * h
                    val right = max(pts[0].x, pts[1].x) * w
                    val bottom = max(pts[0].y, pts[1].y) * h
                    val radius = min(right - left, bottom - top) * 0.08f
                    path.addRoundRect(RectF(left, top, right, bottom), radius, radius, Path.Direction.CW)
                }
            }
            ShapeKind.OVAL -> {
                if (pts.size >= 2) {
                    val left = min(pts[0].x, pts[1].x) * w
                    val top = min(pts[0].y, pts[1].y) * h
                    val right = max(pts[0].x, pts[1].x) * w
                    val bottom = max(pts[0].y, pts[1].y) * h
                    path.addOval(RectF(left, top, right, bottom), Path.Direction.CW)
                }
            }
            ShapeKind.STAR -> {
                if (pts.size >= 2) {
                    val left = min(pts[0].x, pts[1].x) * w
                    val top = min(pts[0].y, pts[1].y) * h
                    val right = max(pts[0].x, pts[1].x) * w
                    val bottom = max(pts[0].y, pts[1].y) * h
                    val cx = (left + right) * 0.5f
                    val cy = (top + bottom) * 0.5f
                    val rx = max(6f, (right - left) * 0.5f)
                    val ry = max(6f, (bottom - top) * 0.5f)
                    val innerScale = 0.44f
                    val spikes = 5
                    for (i in 0 until spikes * 2) {
                        val angle = -PI / 2.0 + i * (PI / spikes)
                        val rX = if (i % 2 == 0) rx else rx * innerScale
                        val rY = if (i % 2 == 0) ry else ry * innerScale
                        val px = cx + (rX * cos(angle)).toFloat()
                        val py = cy + (rY * sin(angle)).toFloat()
                        if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                    }
                    path.close()
                }
            }
            ShapeKind.PATH -> {
                if (pts.size == 1) {
                    path.addCircle(pts[0].x * w, pts[0].y * h, max(2f, shape.strokeWidth * 0.5f), Path.Direction.CW)
                } else if (pts.size >= 2) {
                    path.moveTo(pts[0].x * w, pts[0].y * h)
                    for (i in 1 until pts.lastIndex) {
                        val p0 = pts[i]
                        val p1 = pts[i + 1]
                        val midX = ((p0.x + p1.x) * 0.5f) * w
                        val midY = ((p0.y + p1.y) * 0.5f) * h
                        path.quadTo(p0.x * w, p0.y * h, midX, midY)
                    }
                    val last = pts.last()
                    path.lineTo(last.x * w, last.y * h)
                }
            }
        }
        return path
    }

    private fun drawSelectionOverlay(canvas: Canvas, shape: VectorShape, w: Float, h: Float) {
        val bounds = VectorAnimationEngine.shapeBounds(shape)
        val pad = 8f
        val rect = RectF(
            bounds.left * w - pad,
            bounds.top * h - pad,
            bounds.right * w + pad,
            bounds.bottom * h + pad
        )
        val boxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF38BDF8.toInt()
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }
        val handlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
            style = Paint.Style.FILL
        }
        val handleBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF38BDF8.toInt()
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
        }

        canvas.save()
        canvas.rotate(shape.rotationDeg, rect.centerX(), rect.centerY())
        canvas.drawRect(rect, boxPaint)
        val corners = listOf(
            rect.left to rect.top,
            rect.right to rect.top,
            rect.right to rect.bottom,
            rect.left to rect.bottom
        )
        for ((cx, cy) in corners) {
            canvas.drawCircle(cx, cy, 8f, handlePaint)
            canvas.drawCircle(cx, cy, 8f, handleBorder)
        }
        canvas.restore()
    }

    private fun buildColorFilter(filterType: VectorFilterType, intensity: Float): ColorMatrixColorFilter? {
        val t = intensity.coerceIn(0f, 1f)
        if (filterType == VectorFilterType.NONE || filterType == VectorFilterType.BLUR || filterType == VectorFilterType.GLOW || t <= 0.01f) {
            return null
        }

        val target = ColorMatrix()
        when (filterType) {
            VectorFilterType.FROST -> {
                target.set(
                    floatArrayOf(
                        0.82f, 0.05f, 0.05f, 0f, -8f,
                        0.05f, 0.96f, 0.12f, 0f, 10f,
                        0.08f, 0.18f, 1.18f, 0f, 28f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            }
            VectorFilterType.SEPIA -> {
                target.set(
                    floatArrayOf(
                        0.393f, 0.769f, 0.189f, 0f, 12f,
                        0.349f, 0.686f, 0.168f, 0f, 4f,
                        0.272f, 0.534f, 0.131f, 0f, -8f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            }
            VectorFilterType.NOIR -> {
                val sat = ColorMatrix().apply { setSaturation(0f) }
                val contrast = 1.45f
                val shift = (-0.5f * contrast + 0.5f) * 255f
                val contrastMat = ColorMatrix(
                    floatArrayOf(
                        contrast, 0f, 0f, 0f, shift,
                        0f, contrast, 0f, 0f, shift,
                        0f, 0f, contrast, 0f, shift,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
                target.setConcat(contrastMat, sat)
            }
            VectorFilterType.CYBER -> {
                target.set(
                    floatArrayOf(
                        1.35f, -0.15f, 0.25f, 0f, 8f,
                        -0.1f, 1.25f, 0.15f, 0f, 6f,
                        0.25f, 0.1f, 1.4f, 0f, 18f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            }
            VectorFilterType.THERMAL -> {
                target.set(
                    floatArrayOf(
                        1.35f, 0.2f, -0.1f, 0f, 28f,
                        0.15f, 0.85f, -0.05f, 0f, 6f,
                        -0.1f, 0.05f, 0.65f, 0f, -12f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            }
            else -> return null
        }

        val identity = floatArrayOf(
            1f, 0f, 0f, 0f, 0f,
            0f, 1f, 0f, 0f, 0f,
            0f, 0f, 1f, 0f, 0f,
            0f, 0f, 0f, 1f, 0f
        )
        val targetArr = target.array
        val blended = FloatArray(20) { idx ->
            identity[idx] + (targetArr[idx] - identity[idx]) * t
        }
        return ColorMatrixColorFilter(ColorMatrix(blended))
    }
}
