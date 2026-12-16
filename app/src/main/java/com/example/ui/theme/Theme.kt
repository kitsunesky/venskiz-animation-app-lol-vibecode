package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val VenskizDarkColorScheme = darkColorScheme(
    primary = GlacialCyan,
    onPrimary = DeepSlateInk,
    primaryContainer = Color(0xFF0C4A6E),
    onPrimaryContainer = GlacialIce,
    secondary = TweenMint,
    onSecondary = DeepSlateInk,
    secondaryContainer = Color(0xFF064E3B),
    onSecondaryContainer = Color(0xFFA7F3D0),
    tertiary = KeyframeCoral,
    onTertiary = DeepSlateInk,
    tertiaryContainer = Color(0xFF881337),
    onTertiaryContainer = Color(0xFFFFE4E6),
    background = AlpineMidnight,
    onBackground = SnowInk,
    surface = AlpineSlate,
    onSurface = SnowInk,
    surfaceVariant = AlpinePanel,
    onSurfaceVariant = MistInk,
    surfaceContainerLowest = AlpineMidnight,
    surfaceContainerLow = AlpineSlate,
    surfaceContainer = AlpinePanel,
    surfaceContainerHigh = AlpineCard,
    surfaceContainerHighest = Color(0xFF283A54),
    outline = AlpineBorder,
    outlineVariant = Color(0xFF1C293B),
    error = Color(0xFFF87171),
    onError = DeepSlateInk,
)

private val VenskizLightColorScheme = lightColorScheme(
    primary = DeepCyanPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE0F2FE),
    onPrimaryContainer = Color(0xFF0C4A6E),
    secondary = Color(0xFF059669),
    onSecondary = Color.White,
    tertiary = Color(0xFFE11D48),
    onTertiary = Color.White,
    background = LightSnowBg,
    onBackground = Color(0xFF0F172A),
    surface = LightIceSurface,
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFE8F0F8),
    onSurfaceVariant = Color(0xFF475569),
    outline = LightAlpineBorder,
)

val VenskizShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp),
)

@Composable
fun VenskizTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) VenskizDarkColorScheme else VenskizLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = VenskizTypography,
        shapes = VenskizShapes,
        content = content
    )
}
