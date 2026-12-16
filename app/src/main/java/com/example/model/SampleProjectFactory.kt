package com.example.model

import java.util.UUID

object SampleProjectFactory {

    fun createBlankProject(
        userId: String,
        title: String = "New Vector Scene",
        fps: Int = 24,
        totalFrames: Int = 48,
        aspectRatio: StageAspectRatio = StageAspectRatio.WIDE_16_9,
        backgroundColorHex: Long = 0xFF0E1A2BL,
    ): AnimationProject {
        return AnimationProject(
            userId = userId,
            title = title.trim().ifEmpty { "New Vector Scene" }.take(80),
            fps = fps.coerceIn(1, 60),
            totalFrames = totalFrames.coerceIn(1, 240),
            aspectRatio = aspectRatio,
            backgroundColorHex = backgroundColorHex,
            stageFilterType = VectorFilterType.NONE,
            stageFilterIntensity = 0.4f,
            dropShadowEnabled = false,
            onionSkinEnabled = true,
            layers = listOf(
                AnimationLayer(
                    id = "layer_${UUID.randomUUID().toString().take(8)}",
                    name = "Vector 1",
                    visible = true,
                    locked = false,
                    filterType = VectorFilterType.NONE,
                    filterIntensity = 0.5f,
                    keyframes = listOf(KeyframeData(frameIndex = 0))
                )
            )
        )
    }

    fun createAlpineSnowballSample(userId: String): AnimationProject {
        val mountainLeft = VectorShape(
            id = "bg_mtn_l",
            kind = ShapeKind.PATH,
            points = listOf(
                VecPoint(0.02f, 0.92f),
                VecPoint(0.28f, 0.34f),
                VecPoint(0.56f, 0.92f),
                VecPoint(0.02f, 0.92f),
            ),
            fillColor = 0xFF1E3A5FL,
            strokeColor = 0xFF7DD3FCL,
            strokeWidth = 3f,
            filled = true
        )
        val mountainCap = VectorShape(
            id = "bg_mtn_cap",
            kind = ShapeKind.PATH,
            points = listOf(
                VecPoint(0.19f, 0.53f),
                VecPoint(0.28f, 0.34f),
                VecPoint(0.37f, 0.53f),
                VecPoint(0.31f, 0.48f),
                VecPoint(0.26f, 0.55f),
                VecPoint(0.19f, 0.53f),
            ),
            fillColor = 0xFFF8FAFC,
            strokeColor = 0xFFE0F2FEL,
            strokeWidth = 2f,
            filled = true
        )
        val mountainRight = VectorShape(
            id = "bg_mtn_r",
            kind = ShapeKind.PATH,
            points = listOf(
                VecPoint(0.42f, 0.92f),
                VecPoint(0.72f, 0.25f),
                VecPoint(0.98f, 0.92f),
                VecPoint(0.42f, 0.92f),
            ),
            fillColor = 0xFF162C49L,
            strokeColor = 0xFF38BDF8L,
            strokeWidth = 3f,
            filled = true
        )
        val rightCap = VectorShape(
            id = "bg_mtn_rcap",
            kind = ShapeKind.PATH,
            points = listOf(
                VecPoint(0.61f, 0.50f),
                VecPoint(0.72f, 0.25f),
                VecPoint(0.82f, 0.49f),
                VecPoint(0.75f, 0.43f),
                VecPoint(0.69f, 0.52f),
                VecPoint(0.61f, 0.50f),
            ),
            fillColor = 0xFFFFFFFFL,
            strokeColor = 0xFFBAE6FDL,
            strokeWidth = 2f,
            filled = true
        )

        val ballBase = VectorShape(
            id = "hero_orb",
            kind = ShapeKind.OVAL,
            points = listOf(VecPoint(0.12f, 0.16f), VecPoint(0.24f, 0.34f)),
            fillColor = 0xFF38BDF8L,
            strokeColor = 0xFFFFFFFFL,
            strokeWidth = 4f,
            filled = true
        )
        val starOrbit = VectorShape(
            id = "hero_spark",
            kind = ShapeKind.STAR,
            points = listOf(VecPoint(0.14f, 0.19f), VecPoint(0.22f, 0.31f)),
            fillColor = 0xFFFFFFFFL,
            strokeColor = 0xFFBAE6FDL,
            strokeWidth = 2f,
            filled = true
        )

        val kf0 = KeyframeData(
            frameIndex = 0,
            tweenEnabled = true,
            easing = EasingType.EASE_IN,
            shapes = listOf(ballBase, starOrbit)
        )
        val kf14 = KeyframeData(
            frameIndex = 14,
            tweenEnabled = true,
            easing = EasingType.EASE_OUT,
            shapes = listOf(
                ballBase.copy(tx = 0.28f, ty = 0.50f, scaleX = 1.25f, scaleY = 0.78f, fillColor = 0xFFFB7185L),
                starOrbit.copy(tx = 0.28f, ty = 0.50f, rotationDeg = 140f, scaleX = 0.9f, scaleY = 0.9f)
            )
        )
        val kf28 = KeyframeData(
            frameIndex = 28,
            tweenEnabled = true,
            easing = EasingType.BOUNCE,
            shapes = listOf(
                ballBase.copy(tx = 0.58f, ty = 0.04f, scaleX = 1.0f, scaleY = 1.0f, fillColor = 0xFF34D399L),
                starOrbit.copy(tx = 0.58f, ty = 0.04f, rotationDeg = 280f, scaleX = 1.2f, scaleY = 1.2f)
            )
        )
        val kf47 = KeyframeData(
            frameIndex = 47,
            tweenEnabled = false,
            easing = EasingType.LINEAR,
            shapes = listOf(
                ballBase.copy(tx = 0.0f, ty = 0.0f, scaleX = 1.0f, scaleY = 1.0f, fillColor = 0xFF38BDF8L),
                starOrbit.copy(tx = 0.0f, ty = 0.0f, rotationDeg = 360f, scaleX = 1.0f, scaleY = 1.0f)
            )
        )

        val cometTrail = VectorShape(
            id = "ribbon_1",
            kind = ShapeKind.PATH,
            points = listOf(
                VecPoint(0.10f, 0.24f),
                VecPoint(0.28f, 0.42f),
                VecPoint(0.46f, 0.72f),
                VecPoint(0.70f, 0.28f),
            ),
            fillColor = 0x00000000L,
            strokeColor = 0xFF7DD3FCL,
            strokeWidth = 4f,
            filled = false,
            alpha = 0.55f
        )

        return AnimationProject(
            userId = userId,
            title = "Alpine Snowball Bounce",
            fps = 24,
            totalFrames = 48,
            aspectRatio = StageAspectRatio.WIDE_16_9,
            backgroundColorHex = 0xFF0D1B2AL,
            stageFilterType = VectorFilterType.FROST,
            stageFilterIntensity = 0.25f,
            dropShadowEnabled = true,
            onionSkinEnabled = false,
            layers = listOf(
                AnimationLayer(
                    id = "layer_peaks",
                    name = "Alpine Peaks",
                    visible = true,
                    locked = false,
                    filterType = VectorFilterType.NONE,
                    filterIntensity = 0f,
                    keyframes = listOf(
                        KeyframeData(
                            frameIndex = 0,
                            tweenEnabled = false,
                            shapes = listOf(mountainLeft, mountainCap, mountainRight, rightCap)
                        )
                    )
                ),
                AnimationLayer(
                    id = "layer_ribbon",
                    name = "Motion Arc",
                    visible = true,
                    locked = false,
                    filterType = VectorFilterType.GLOW,
                    filterIntensity = 0.65f,
                    keyframes = listOf(
                        KeyframeData(
                            frameIndex = 0,
                            tweenEnabled = true,
                            easing = EasingType.EASE_IN_OUT,
                            shapes = listOf(cometTrail.copy(alpha = 0.25f))
                        ),
                        KeyframeData(
                            frameIndex = 24,
                            tweenEnabled = true,
                            easing = EasingType.EASE_IN_OUT,
                            shapes = listOf(cometTrail.copy(alpha = 0.85f, strokeColor = 0xFF34D399L))
                        ),
                        KeyframeData(
                            frameIndex = 47,
                            tweenEnabled = false,
                            shapes = listOf(cometTrail.copy(alpha = 0.25f))
                        )
                    )
                ),
                AnimationLayer(
                    id = "layer_orb",
                    name = "Glacial Orb",
                    visible = true,
                    locked = false,
                    filterType = VectorFilterType.GLOW,
                    filterIntensity = 0.55f,
                    keyframes = listOf(kf0, kf14, kf28, kf47)
                )
            )
        )
    }

    fun createPrismPulseSample(userId: String): AnimationProject {
        val hexRing = VectorShape(
            id = "prism_ring",
            kind = ShapeKind.RECT,
            points = listOf(VecPoint(0.36f, 0.26f), VecPoint(0.64f, 0.74f)),
            fillColor = 0xFF1D4ED8L,
            strokeColor = 0xFF38BDF8L,
            strokeWidth = 6f,
            filled = true,
            alpha = 0.85f
        )
        val starCore = VectorShape(
            id = "prism_star",
            kind = ShapeKind.STAR,
            points = listOf(VecPoint(0.38f, 0.30f), VecPoint(0.62f, 0.70f)),
            fillColor = 0xFFFB7185L,
            strokeColor = 0xFFFFFFFFL,
            strokeWidth = 4f,
            filled = true
        )

        return AnimationProject(
            userId = userId,
            title = "Venskiz Prism Pulse",
            fps = 24,
            totalFrames = 36,
            aspectRatio = StageAspectRatio.WIDE_16_9,
            backgroundColorHex = 0xFF090D16L,
            stageFilterType = VectorFilterType.CYBER,
            stageFilterIntensity = 0.5f,
            dropShadowEnabled = true,
            onionSkinEnabled = false,
            layers = listOf(
                AnimationLayer(
                    id = "layer_prism",
                    name = "Prism Frame",
                    filterType = VectorFilterType.GLOW,
                    filterIntensity = 0.75f,
                    keyframes = listOf(
                        KeyframeData(0, tweenEnabled = true, easing = EasingType.EASE_IN_OUT, shapes = listOf(hexRing)),
                        KeyframeData(18, tweenEnabled = true, easing = EasingType.EASE_IN_OUT, shapes = listOf(hexRing.copy(rotationDeg = 90f, scaleX = 1.25f, scaleY = 1.25f, fillColor = 0xFF7C3AEDL))),
                        KeyframeData(35, tweenEnabled = false, shapes = listOf(hexRing.copy(rotationDeg = 180f, scaleX = 1f, scaleY = 1f)))
                    )
                ),
                AnimationLayer(
                    id = "layer_core",
                    name = "Star Core",
                    filterType = VectorFilterType.GLOW,
                    filterIntensity = 0.85f,
                    keyframes = listOf(
                        KeyframeData(0, tweenEnabled = true, easing = EasingType.BOUNCE, shapes = listOf(starCore)),
                        KeyframeData(18, tweenEnabled = true, easing = EasingType.EASE_OUT, shapes = listOf(starCore.copy(rotationDeg = -180f, scaleX = 0.65f, scaleY = 0.65f, fillColor = 0xFF34D399L))),
                        KeyframeData(35, tweenEnabled = false, shapes = listOf(starCore.copy(rotationDeg = -360f, scaleX = 1f, scaleY = 1f)))
                    )
                )
            )
        )
    }
}
