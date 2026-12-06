package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val BlockWildColorScheme = darkColorScheme(
    primary = MossEmerald,
    onPrimary = WarmParchment,
    primaryContainer = WeatheredBark,
    onPrimaryContainer = WarmParchment,
    secondary = SunlitAmber,
    onSecondary = DeepObsidian,
    secondaryContainer = MossStoneSurface,
    onSecondaryContainer = WarmParchment,
    tertiary = HarvestGold,
    onTertiary = DeepObsidian,
    background = DeepObsidian,
    onBackground = WarmParchment,
    surface = SlateTimber,
    onSurface = WarmParchment,
    surfaceVariant = MossStoneSurface,
    onSurfaceVariant = MutedLichen,
    outline = StoneBorder,
    error = CrimsonHeart,
    onError = WarmParchment
)

private val BlockWildShapes = Shapes(
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(10.dp),
    large = RoundedCornerShape(14.dp),
    extraLarge = RoundedCornerShape(18.dp)
)

@Composable
fun BlockWildTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = BlockWildColorScheme,
        typography = BlockWildTypography,
        shapes = BlockWildShapes,
        content = content
    )
}
