package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

data class CockpitAccents(
    val cyan: Color,
    val emerald: Color,
    val amber: Color,
    val coral: Color,
    val cardBorder: Color
)

val LocalCockpitAccents = staticCompositionLocalOf {
    CockpitAccents(
        cyan = ElectricCyan,
        emerald = EmeraldLive,
        amber = AmberWarm,
        coral = CoralAlert,
        cardBorder = CockpitBorder
    )
}

private val CockpitDarkColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = Color(0xFF042229),
    primaryContainer = Color(0xFF0E3A4A),
    onPrimaryContainer = Color(0xFFA5F3FC),
    secondary = EmeraldLive,
    onSecondary = Color(0xFF04261B),
    secondaryContainer = Color(0xFF0D3B2C),
    onSecondaryContainer = Color(0xFFA7F3D0),
    tertiary = AmberWarm,
    onTertiary = Color(0xFF2B1900),
    background = ObsidianBg,
    onBackground = TextPrimaryDark,
    surface = CockpitSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = CockpitSurfaceHigh,
    onSurfaceVariant = TextSecondaryDark,
    outline = CockpitBorder,
    error = CoralAlert,
    onError = Color.White
)

private val CockpitLightColorScheme = lightColorScheme(
    primary = DaylightPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE0F2FE),
    onPrimaryContainer = Color(0xFF075985),
    secondary = Color(0xFF059669),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD1FAE5),
    onSecondaryContainer = Color(0xFF065F46),
    tertiary = Color(0xFFD97706),
    onTertiary = Color.White,
    background = DaylightBg,
    onBackground = TextPrimaryLight,
    surface = DaylightSurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = DaylightSurfaceHigh,
    onSurfaceVariant = TextSecondaryLight,
    outline = Color(0xFFCBD5E1),
    error = CoralAlert,
    onError = Color.White
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp)
)

@Composable
fun YolDostuTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) CockpitDarkColorScheme else CockpitLightColorScheme
    val accents = if (darkTheme) {
        CockpitAccents(
            cyan = ElectricCyan,
            emerald = EmeraldLive,
            amber = AmberWarm,
            coral = CoralAlert,
            cardBorder = CockpitBorder
        )
    } else {
        CockpitAccents(
            cyan = DaylightPrimary,
            emerald = Color(0xFF059669),
            amber = Color(0xFFD97706),
            coral = CoralAlert,
            cardBorder = Color(0xFFCBD5E1)
        )
    }

    CompositionLocalProvider(LocalCockpitAccents provides accents) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content
        )
    }
}
