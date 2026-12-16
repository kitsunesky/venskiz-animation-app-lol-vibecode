package com.example.model

import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.sin

enum class StageAspectRatio(val label: String, val ratio: Float) {
    WIDE_16_9("16:9", 16f / 9f),
    CLASSIC_4_3("4:3", 4f / 3f),
    SQUARE_1_1("1:1", 1f),
    REEL_9_16("9:16", 9f / 16f);

    companion object {
        fun fromLabel(raw: String?): StageAspectRatio =
            entries.firstOrNull { it.label == raw || it.name == raw } ?: WIDE_16_9
    }
}

enum class VectorFilterType(val displayName: String, val shortTag: String) {
    NONE("Crisp Vector", "OFF"),
    FROST("Alpine Frost", "FRST"),
    GLOW("Neon Glow", "GLOW"),
    BLUR("Soft Mist", "BLUR"),
    SEPIA("Vintage Film", "SEPA"),
    NOIR("Noir Contrast", "NOIR"),
    CYBER("Cyber Boost", "CYBR"),
    THERMAL("Thermal Sunset", "THRM");

    companion object {
        fun fromName(raw: String?): VectorFilterType =
            entries.firstOrNull { it.name == raw } ?: NONE
    }
}

enum class EasingType(val displayName: String) {
    LINEAR("Linear"),
    EASE_IN("Ease In"),
    EASE_OUT("Ease Out"),
    EASE_IN_OUT("Ease In-Out"),
    BOUNCE("Bounce");

    fun apply(rawT: Float): Float {
        val t = rawT.coerceIn(0f, 1f)
        return when (this) {
            LINEAR -> t
            EASE_IN -> t * t * t
            EASE_OUT -> 1f - (1f - t).pow(3)
            EASE_IN_OUT -> if (t < 0.5f) 4f * t * t * t else 1f - (-2f * t + 2f).pow(3) / 2f
            BOUNCE -> {
                val n1 = 7.5625f
                val d1 = 2.75f
                var x = t
                when {
                    x < 1f / d1 -> n1 * x * x
                    x < 2f / d1 -> {
                        x -= 1.5f / d1
                        n1 * x * x + 0.75f
                    }
                    x < 2.5f / d1 -> {
                        x -= 2.25f / d1
                        n1 * x * x + 0.9375f
                    }
                    else -> {
                        x -= 2.625f / d1
                        n1 * x * x + 0.984375f
                    }
                }
            }
        }
    }

    companion object {
        fun fromName(raw: String?): EasingType =
            entries.firstOrNull { it.name == raw } ?: EASE_IN_OUT
    }
}

enum class ShapeKind {
    PATH,
    LINE,
    RECT,
    OVAL,
    STAR;

    companion object {
        fun fromName(raw: String?): ShapeKind =
            entries.firstOrNull { it.name == raw } ?: PATH
    }
}

enum class StudioTool(val label: String) {
    SELECT("Select"),
    PEN("Brush"),
    LINE("Line"),
    RECT("Rect"),
    OVAL("Oval"),
    STAR("Star"),
    ERASER("Erase")
}

data class VecPoint(
    val x: Float = 0f,
    val y: Float = 0f,
)

data class VectorShape(
    val id: String = "",
    val kind: ShapeKind = ShapeKind.PATH,
    val points: List<VecPoint> = emptyList(),
    val fillColor: Long = 0xFF38BDF8L,
    val strokeColor: Long = 0xFFFFFFFFL,
    val strokeWidth: Float = 5f,
    val tx: Float = 0f,
    val ty: Float = 0f,
    val rotationDeg: Float = 0f,
    val scaleX: Float = 1f,
    val scaleY: Float = 1f,
    val alpha: Float = 1f,
    val filled: Boolean = true,
)

data class KeyframeData(
    val frameIndex: Int = 0,
    val tweenEnabled: Boolean = false,
    val easing: EasingType = EasingType.EASE_IN_OUT,
    val shapes: List<VectorShape> = emptyList(),
)

data class AnimationLayer(
    val id: String = "layer_1",
    val name: String = "Layer 1",
    val visible: Boolean = true,
    val locked: Boolean = false,
    val filterType: VectorFilterType = VectorFilterType.NONE,
    val filterIntensity: Float = 0.5f,
    val keyframes: List<KeyframeData> = listOf(KeyframeData(frameIndex = 0)),
)

data class AnimationProject(
    val id: String = "",
    val userId: String = "",
    val title: String = "Untitled Scene",
    val fps: Int = 24,
    val totalFrames: Int = 48,
    val aspectRatio: StageAspectRatio = StageAspectRatio.WIDE_16_9,
    val backgroundColorHex: Long = 0xFF0E1A2BL,
    val stageFilterType: VectorFilterType = VectorFilterType.NONE,
    val stageFilterIntensity: Float = 0.45f,
    val dropShadowEnabled: Boolean = false,
    val onionSkinEnabled: Boolean = true,
    val layers: List<AnimationLayer> = listOf(AnimationLayer()),
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L,
)
