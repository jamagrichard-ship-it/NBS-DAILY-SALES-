package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val NbsDarkColorScheme = darkColorScheme(
    primary = CardLime,
    onPrimary = CardInk,
    primaryContainer = NavySurfaceElevated,
    onPrimaryContainer = TextPrimary,
    secondary = CardYellow,
    onSecondary = CardInk,
    secondaryContainer = NavySurfaceVariant,
    onSecondaryContainer = TextPrimary,
    tertiary = CardPink,
    onTertiary = CardInk,
    background = NavyBackground,
    onBackground = TextPrimary,
    surface = NavySurface,
    onSurface = TextPrimary,
    surfaceVariant = NavySurfaceVariant,
    onSurfaceVariant = TextSecondary,
    outline = NavyBorder,
    error = NegativeCoral,
    onError = CardInk
)

private val NbsShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun NbsSalesMonitorTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = NbsDarkColorScheme,
        typography = NbsTypography,
        shapes = NbsShapes,
        content = content
    )
}
