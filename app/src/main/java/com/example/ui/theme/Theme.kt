package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val DarkColors = darkColorScheme(
    primary = ElectricViolet,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF2B1B4D),
    onPrimaryContainer = Color(0xFFF3E8FF),
    secondary = RosePink,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF471530),
    onSecondaryContainer = Color(0xFFFFD9E8),
    tertiary = ElectricBlue,
    onTertiary = Color(0xFF041C2C),
    tertiaryContainer = Color(0xFF0F2D45),
    onTertiaryContainer = Color(0xFFD6F1FF),
    background = ObsidianBg,
    onBackground = Color(0xFFF4F6FF),
    surface = MidnightNavy,
    onSurface = Color(0xFFF4F6FF),
    surfaceVariant = DeepCardSurface,
    onSurfaceVariant = Color(0xFFAEB5D6),
    surfaceContainerHigh = ElevatedCardSurface,
    outline = DarkOutline,
    outlineVariant = Color(0xFF202744),
    error = ErrorCoral,
    onError = Color(0xFF2A0707)
)

private val LightColors = lightColorScheme(
    primary = LightVioletPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEDE9FE),
    onPrimaryContainer = Color(0xFF2E1065),
    secondary = LightPinkSecondary,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFCE7F3),
    onSecondaryContainer = Color(0xFF500724),
    tertiary = LightBlueTertiary,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFE0F2FE),
    onTertiaryContainer = Color(0xFF082F49),
    background = LightLavenderBg,
    onBackground = LightTextPrimary,
    surface = LightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightTextSecondary,
    surfaceContainerHigh = Color(0xFFE6E0F5),
    outline = LightOutline,
    outlineVariant = Color(0xFFE9E4F5),
    error = Color(0xFFDC2626),
    onError = Color.White
)

private val UsAndOnlyShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun UsAndOnlyTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColors else LightColors
    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = UsAndOnlyShapes,
        content = content
    )
}
