package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val DragonDarkColorScheme = darkColorScheme(
    primary = SaiyanOrange,
    onPrimary = Color(0xFF090B10),
    primaryContainer = Color(0xFF472000),
    onPrimaryContainer = KiGold,
    secondary = GodCyan,
    onSecondary = Color(0xFF04141D),
    secondaryContainer = Color(0xFF003647),
    onSecondaryContainer = Color(0xFFB3F5FF),
    tertiary = KiGold,
    onTertiary = Color(0xFF1F1600),
    background = DeepVoid,
    onBackground = TextPrimary,
    surface = ObsidianSurface,
    onSurface = TextPrimary,
    surfaceVariant = ElevatedPanel,
    onSurfaceVariant = TextSecondary,
    outline = CardBorder,
    error = BeastCrimson,
    onError = Color.White,
)

private val DragonShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
)

@Composable
fun DragonCamTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = DragonDarkColorScheme,
        typography = DragonTypography,
        shapes = DragonShapes,
        content = content,
    )
}
