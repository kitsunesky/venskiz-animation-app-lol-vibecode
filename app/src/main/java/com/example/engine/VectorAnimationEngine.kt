package com.example.engine

import com.example.model.AnimationLayer
import com.example.model.KeyframeData
import com.example.model.ShapeKind
import com.example.model.VecPoint
import com.example.model.VectorShape
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

data class OnionSkinSnapshot(
    val previousShapes: List<VectorShape>,
    val nextShapes: List<VectorShape>,
)

object VectorAnimationEngine {

    fun evaluateLayerAtFrame(layer: AnimationLayer, frameIndex: Int): List<VectorShape> {
        if (layer.keyframes.isEmpty()) return emptyList()
        val sorted = layer.keyframes.sortedBy { it.frameIndex }

        var prevKf: KeyframeData? = null
        var nextKf: KeyframeData? = null

        for (kf in sorted) {
            if (kf.frameIndex <= frameIndex) {
                prevKf = kf
            } else {
                nextKf = kf
                break
            }
        }

        val anchor = prevKf ?: return emptyList()
        if (anchor.frameIndex == frameIndex || !anchor.tweenEnabled || nextKf == null) {
            return anchor.shapes
        }

        val span = (nextKf.frameIndex - anchor.frameIndex).coerceAtLeast(1)
        val rawT = (frameIndex - anchor.frameIndex).toFloat() / span.toFloat()
        val t = anchor.easing.apply(rawT)

        val nextById = nextKf.shapes.associateBy { it.id }
        return anchor.shapes.map { startShape ->
            val endShape = nextById[startShape.id]
            if (endShape == null) {
                startShape
            } else {
                interpolateShape(startShape, endShape, t)
            }
        }
    }

    fun getOnionSkinSnapshots(layer: AnimationLayer, currentFrame: Int): OnionSkinSnapshot {
        val sorted = layer.keyframes.sortedBy { it.frameIndex }
        val prev = sorted.lastOrNull { it.frameIndex < currentFrame }?.shapes.orEmpty()
        val next = sorted.firstOrNull { it.frameIndex > currentFrame }?.shapes.orEmpty()
        return OnionSkinSnapshot(previousShapes = prev, nextShapes = next)
    }

    fun interpolateShape(start: VectorShape, end: VectorShape, t: Float): VectorShape {
        val clamped = t.coerceIn(0f, 1f)
        val lerpedPoints = if (start.points.size == end.points.size) {
            start.points.zip(end.points) { p1, p2 ->
                VecPoint(
                    x = lerp(p1.x, p2.x, clamped),
                    y = lerp(p1.y, p2.y, clamped)
                )
            }
        } else {
            start.points
        }

        return start.copy(
            points = lerpedPoints,
            fillColor = lerpArgb(start.fillColor, end.fillColor, clamped),
            strokeColor = lerpArgb(start.strokeColor, end.strokeColor, clamped),
            strokeWidth = lerp(start.strokeWidth, end.strokeWidth, clamped),
            tx = lerp(start.tx, end.tx, clamped),
            ty = lerp(start.ty, end.ty, clamped),
            rotationDeg = lerp(start.rotationDeg, end.rotationDeg, clamped),
            scaleX = lerp(start.scaleX, end.scaleX, clamped),
            scaleY = lerp(start.scaleY, end.scaleY, clamped),
            alpha = lerp(start.alpha, end.alpha, clamped).coerceIn(0f, 1f)
        )
    }

    fun simplifyStroke(points: List<VecPoint>, epsilon: Float = 0.0045f): List<VecPoint> {
        if (points.size <= 2) return points
        var maxDist = 0f
        var index = 0
        val first = points.first()
        val last = points.last()

        for (i in 1 until points.lastIndex) {
            val d = perpendicularDistance(points[i], first, last)
            if (d > maxDist) {
                index = i
                maxDist = d
            }
        }

        return if (maxDist > epsilon) {
            val left = simplifyStroke(points.subList(0, index + 1), epsilon)
            val right = simplifyStroke(points.subList(index, points.size), epsilon)
            left.dropLast(1) + right
        } else {
            listOf(first, last)
        }
    }

    fun hitTestShape(shapes: List<VectorShape>, target: VecPoint, tolerance: Float = 0.045f): VectorShape? {
        for (shape in shapes.asReversed()) {
            if (isPointInsideShape(shape, target, tolerance)) {
                return shape
            }
        }
        return null
    }

    fun shapeBounds(shape: VectorShape): ShapeBounds {
        if (shape.points.isEmpty()) return ShapeBounds(0f, 0f, 0f, 0f)
        var minX = Float.MAX_VALUE
        var minY = Float.MAX_VALUE
        var maxX = -Float.MAX_VALUE
        var maxY = -Float.MAX_VALUE
        for (pt in shape.points) {
            minX = min(minX, pt.x)
            minY = min(minY, pt.y)
            maxX = max(maxX, pt.x)
            maxY = max(maxY, pt.y)
        }
        val cx = (minX + maxX) * 0.5f
        val cy = (minY + maxY) * 0.5f
        val halfW = ((maxX - minX) * 0.5f) * shape.scaleX
        val halfH = ((maxY - minY) * 0.5f) * shape.scaleY
        return ShapeBounds(
            left = cx + shape.tx - halfW,
            top = cy + shape.ty - halfH,
            right = cx + shape.tx + halfW,
            bottom = cy + shape.ty + halfH
        )
    }

    private fun isPointInsideShape(shape: VectorShape, target: VecPoint, tolerance: Float): Boolean {
        if (shape.points.isEmpty()) return false
        val bounds = shapeBounds(shape)
        val cx = (bounds.left + bounds.right) * 0.5f
        val cy = (bounds.top + bounds.bottom) * 0.5f

        // Inverse-rotate target around transformed center
        val rad = (-shape.rotationDeg * PI / 180.0)
        val cosR = cos(rad).toFloat()
        val sinR = sin(rad).toFloat()
        val dx = target.x - cx
        val dy = target.y - cy
        val localX = cx + dx * cosR - dy * sinR
        val localY = cy + dx * sinR + dy * cosR

        return when (shape.kind) {
            ShapeKind.RECT, ShapeKind.OVAL, ShapeKind.STAR -> {
                localX in (bounds.left - tolerance)..(bounds.right + tolerance) &&
                    localY in (bounds.top - tolerance)..(bounds.bottom + tolerance)
            }
            ShapeKind.LINE, ShapeKind.PATH -> {
                val baseCx = shape.points.map { it.x }.average().toFloat()
                val baseCy = shape.points.map { it.y }.average().toFloat()
                val transformed = shape.points.map { p ->
                    VecPoint(
                        x = baseCx + (p.x - baseCx) * shape.scaleX + shape.tx,
                        y = baseCy + (p.y - baseCy) * shape.scaleY + shape.ty
                    )
                }
                if (transformed.size == 1) {
                    hypot(localX - transformed[0].x, localY - transformed[0].y) <= tolerance
                } else {
                    var hit = false
                    for (i in 0 until transformed.lastIndex) {
                        if (perpendicularDistance(VecPoint(localX, localY), transformed[i], transformed[i + 1]) <= tolerance) {
                            val segMinX = min(transformed[i].x, transformed[i + 1].x) - tolerance
                            val segMaxX = max(transformed[i].x, transformed[i + 1].x) + tolerance
                            val segMinY = min(transformed[i].y, transformed[i + 1].y) - tolerance
                            val segMaxY = max(transformed[i].y, transformed[i + 1].y) + tolerance
                            if (localX in segMinX..segMaxX && localY in segMinY..segMaxY) {
                                hit = true
                                break
                            }
                        }
                    }
                    hit
                }
            }
        }
    }

    private fun perpendicularDistance(p: VecPoint, a: VecPoint, b: VecPoint): Float {
        val dx = b.x - a.x
        val dy = b.y - a.y
        val length = hypot(dx, dy)
        if (length < 1e-6f) return hypot(p.x - a.x, p.y - a.y)
        return abs(dy * p.x - dx * p.y + b.x * a.y - b.y * a.x) / length
    }

    private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

    fun lerpArgb(c1: Long, c2: Long, t: Float): Long {
        val a1 = ((c1 ushr 24) and 0xFF).toFloat()
        val r1 = ((c1 ushr 16) and 0xFF).toFloat()
        val g1 = ((c1 ushr 8) and 0xFF).toFloat()
        val b1 = (c1 and 0xFF).toFloat()

        val a2 = ((c2 ushr 24) and 0xFF).toFloat()
        val r2 = ((c2 ushr 16) and 0xFF).toFloat()
        val g2 = ((c2 ushr 8) and 0xFF).toFloat()
        val b2 = (c2 and 0xFF).toFloat()

        val a = lerp(a1, a2, t).toInt().coerceIn(0, 255)
        val r = lerp(r1, r2, t).toInt().coerceIn(0, 255)
        val g = lerp(g1, g2, t).toInt().coerceIn(0, 255)
        val b = lerp(b1, b2, t).toInt().coerceIn(0, 255)

        return ((a.toLong() shl 24) or (r.toLong() shl 16) or (g.toLong() shl 8) or b.toLong()) and 0xFFFFFFFFL
    }
}

data class ShapeBounds(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top
    val centerX: Float get() = (left + right) * 0.5f
    val centerY: Float get() = (top + bottom) * 0.5f
}
