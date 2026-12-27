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

private val NavDarkColorScheme = darkColorScheme(
    primary = NavPrimaryBlueDark,
    onPrimary = Color(0xFF001A43),
    primaryContainer = Color(0xFF0D2E5E),
    onPrimaryContainer = Color(0xFFD6E6FF),
    secondary = SignalGreenDark,
    onSecondary = Color(0xFF002116),
    secondaryContainer = Color(0xFF0A3828),
    onSecondaryContainer = Color(0xFFAEF6D7),
    tertiary = SignalAmber,
    onTertiary = Color(0xFF2E1A00),
    error = SignalRed,
    onError = Color.White,
    background = DarkBg,
    onBackground = DarkTextPrimary,
    surface = DarkSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkTextSecondary,
    outline = DarkOutline,
    outlineVariant = Color(0xFF1D2C46),
)

private val NavLightColorScheme = lightColorScheme(
    primary = NavPrimaryBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE0ECFF),
    onPrimaryContainer = Color(0xFF001D4D),
    secondary = SignalGreen,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD7F7EA),
    onSecondaryContainer = Color(0xFF003322),
    tertiary = SignalAmber,
    onTertiary = Color(0xFF2E1A00),
    error = SignalRed,
    onError = Color.White,
    background = LightBg,
    onBackground = LightTextPrimary,
    surface = LightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightTextSecondary,
    outline = LightOutline,
    outlineVariant = Color(0xFFE2E8F0),
)

val NavShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun VoiceNavTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    careMode: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) NavDarkColorScheme else NavLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = if (careMode) CareTypography else AppTypography,
        shapes = NavShapes,
        content = content,
    )
}
