package com.example

import com.example.engine.HtmlAnimationExporter
import com.example.engine.VectorAnimationEngine
import com.example.model.AnimationLayer
import com.example.model.EasingType
import com.example.model.KeyframeData
import com.example.model.SampleProjectFactory
import com.example.model.ShapeKind
import com.example.model.VecPoint
import com.example.model.VectorShape
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VectorAnimationEngineTest {

    @Test
    fun tweenInterpolationComputesMidpointTransformAndColor() {
        val startShape = VectorShape(
            id = "orb_1",
            kind = ShapeKind.OVAL,
            points = listOf(VecPoint(0.1f, 0.1f), VecPoint(0.2f, 0.2f)),
            fillColor = 0xFF000000L,
            strokeColor = 0xFFFFFFFFL,
            tx = 0.0f,
            ty = 0.0f,
            rotationDeg = 0f,
            scaleX = 1f,
            scaleY = 1f,
            alpha = 1f
        )
        val endShape = startShape.copy(
            fillColor = 0xFFFFFFFFL,
            tx = 0.6f,
            ty = 0.4f,
            rotationDeg = 180f,
            scaleX = 2f,
            scaleY = 2f,
            alpha = 0.5f
        )

        val layer = AnimationLayer(
            id = "layer_test",
            keyframes = listOf(
                KeyframeData(frameIndex = 0, tweenEnabled = true, easing = EasingType.LINEAR, shapes = listOf(startShape)),
                KeyframeData(frameIndex = 10, tweenEnabled = false, shapes = listOf(endShape))
            )
        )

        val mid = VectorAnimationEngine.evaluateLayerAtFrame(layer, 5).first()
        assertEquals(0.3f, mid.tx, 0.001f)
        assertEquals(0.2f, mid.ty, 0.001f)
        assertEquals(90f, mid.rotationDeg, 0.01f)
        assertEquals(1.5f, mid.scaleX, 0.001f)
        assertEquals(0.75f, mid.alpha, 0.001f)
    }

    @Test
    fun simplifyStrokeReducesCollinearPoints() {
        val raw = listOf(
            VecPoint(0f, 0f),
            VecPoint(0.2f, 0.0001f),
            VecPoint(0.5f, 0f),
            VecPoint(0.8f, 0.0002f),
            VecPoint(1f, 0f)
        )
        val simplified = VectorAnimationEngine.simplifyStroke(raw, epsilon = 0.01f)
        assertEquals(2, simplified.size)
        assertEquals(0f, simplified.first().x, 0.0001f)
        assertEquals(1f, simplified.last().x, 0.0001f)
    }

    @Test
    fun hitTestSelectsTopmostTranslatedRect() {
        val rect = VectorShape(
            id = "rect_1",
            kind = ShapeKind.RECT,
            points = listOf(VecPoint(0.1f, 0.1f), VecPoint(0.3f, 0.3f)),
            tx = 0.4f,
            ty = 0.4f
        )
        val hit = VectorAnimationEngine.hitTestShape(listOf(rect), VecPoint(0.6f, 0.6f))
        assertNotNull(hit)
        assertEquals("rect_1", hit?.id)
        assertTrue(EasingType.BOUNCE.apply(1f) in 0.98f..1.01f)
    }

    @Test
    fun htmlExporterEmbedsCanvasAndEscapesTitle() {
        val project = SampleProjectFactory.createAlpineSnowballSample("user_1")
            .copy(title = "Snow <Peak> & \"V\"")
        val html = HtmlAnimationExporter.exportToHtml(project)
        assertTrue(html.startsWith("<!DOCTYPE html>"))
        assertTrue(html.contains("<canvas id=\"stage\""))
        assertTrue(html.contains("Snow &lt;Peak&gt; &amp; &quot;V&quot;"))
        assertTrue(html.contains("Alpine Peaks"))
        assertFalse(html.contains("</script>\""))
    }
}
