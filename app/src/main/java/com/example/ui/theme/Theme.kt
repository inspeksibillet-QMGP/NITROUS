package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val DarkColorScheme = darkColorScheme(
    primary = SafetyAmberLight,
    onPrimary = SteelNavy,
    primaryContainer = Color(0xFF78350F),
    onPrimaryContainer = Color(0xFFFEF3C7),
    secondary = Color(0xFF38BDF8),
    onSecondary = SteelNavy,
    secondaryContainer = SteelSlate,
    onSecondaryContainer = Color(0xFFE0F2FE),
    tertiary = SafetyEmerald,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFF064E3B),
    onTertiaryContainer = Color(0xFFD1FAE5),
    background = DarkBackground,
    onBackground = Color(0xFFF8FAFC),
    surface = DarkSurface,
    onSurface = Color(0xFFF8FAFC),
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = Color(0xFFCBD5E1),
    outline = DarkOutline,
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF7F1D1D),
    onErrorContainer = Color(0xFFFEE2E2)
)

private val LightColorScheme = lightColorScheme(
    primary = SafetyAmber,
    onPrimary = Color.White,
    primaryContainer = SafetyAmberContainer,
    onPrimaryContainer = OnSafetyAmberContainer,
    secondary = SteelSlate,
    onSecondary = Color.White,
    secondaryContainer = SteelContainer,
    onSecondaryContainer = OnSteelContainer,
    tertiary = SafetyEmerald,
    onTertiary = Color.White,
    tertiaryContainer = SafetyEmeraldContainer,
    onTertiaryContainer = OnSafetyEmeraldContainer,
    background = LightBackground,
    onBackground = SteelNavy,
    surface = LightSurface,
    onSurface = SteelNavy,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = SteelSlateLight,
    outline = LightOutline,
    error = CriticalCrimson,
    onError = Color.White,
    errorContainer = CriticalCrimsonContainer,
    onErrorContainer = OnCriticalCrimsonContainer
)

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun SiagaK3Theme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
