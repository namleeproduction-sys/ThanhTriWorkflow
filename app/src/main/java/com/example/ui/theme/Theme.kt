package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LiquidGlassDarkColorScheme = darkColorScheme(
    primary = CobaltBright,
    onPrimary = Color(0xFF041433),
    primaryContainer = CobaltContainerDark,
    onPrimaryContainer = Color(0xFFE0F2FE),
    secondary = CyanBright,
    onSecondary = Color(0xFF031F2E),
    secondaryContainer = CyanContainerDark,
    onSecondaryContainer = Color(0xFFD9F7FF),
    tertiary = VioletIridescent,
    onTertiary = Color(0xFF1F1042),
    tertiaryContainer = Color(0xFF2B1B54),
    onTertiaryContainer = Color(0xFFEDE9FE),
    background = MidnightBg,
    onBackground = SlateTextPrimary,
    surface = MidnightSurface,
    onSurface = SlateTextPrimary,
    surfaceVariant = MidnightSurfaceLow,
    onSurfaceVariant = SlateTextSecondary,
    surfaceContainerLowest = MidnightBg,
    surfaceContainerLow = MidnightSurface,
    surfaceContainer = MidnightSurfaceLow,
    surfaceContainerHigh = MidnightSurfaceHigh,
    surfaceContainerHighest = MidnightSurfaceHighest,
    outline = MidnightOutline,
    outlineVariant = MidnightOutlineVariant,
    error = RoseError,
    onError = Color(0xFF3B0613),
    errorContainer = RoseContainerDark,
    onErrorContainer = Color(0xFFFFE4E6)
)

val PagePulseShapes = Shapes(
    extraSmall = RoundedCornerShape(12.dp),
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(34.dp),
)

@Composable
fun PagePulseTheme(
    @Suppress("UNUSED_PARAMETER") darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    // Dedicated dark obsidian-sapphire Liquid Glass theme for crisp 3D optical refraction & contrast
    MaterialTheme(
        colorScheme = LiquidGlassDarkColorScheme,
        typography = Typography,
        shapes = PagePulseShapes,
        content = content
    )
}
