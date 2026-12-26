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
import com.example.data.local.CockpitThemePreset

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
    themePreset: CockpitThemePreset = CockpitThemePreset.BRONZE_LUXE,
    content: @Composable () -> Unit
) {
    val accents = if (!darkTheme) {
        CockpitAccents(
            cyan = DaylightPrimary,
            emerald = Color(0xFF059669),
            amber = Color(0xFFD97706),
            coral = CoralAlert,
            cardBorder = Color(0xFFCBD5E1)
        )
    } else {
        when (themePreset) {
            CockpitThemePreset.BRONZE_LUXE -> CockpitAccents(
                cyan = BronzeGold,
                emerald = Color(0xFF34D399),
                amber = BronzeGoldSoft,
                coral = CoralAlert,
                cardBorder = BronzeCardBorder
            )
            CockpitThemePreset.NEON_CYBER -> CockpitAccents(
                cyan = ElectricCyan,
                emerald = EmeraldLive,
                amber = AmberWarm,
                coral = CoralAlert,
                cardBorder = CockpitBorder
            )
            CockpitThemePreset.SPORT_RED -> CockpitAccents(
                cyan = Color(0xFFFF4D6D),
                emerald = Color(0xFFF59E0B),
                amber = Color(0xFFFB7185),
                coral = Color(0xFFEF4444),
                cardBorder = Color(0xFF4C1D2D)
            )
            CockpitThemePreset.ECO_GREEN -> CockpitAccents(
                cyan = Color(0xFF34D399),
                emerald = Color(0xFF10B981),
                amber = Color(0xFFA3E635),
                coral = CoralAlert,
                cardBorder = Color(0xFF1A4235)
            )
            CockpitThemePreset.OCEAN_BLUE -> CockpitAccents(
                cyan = Color(0xFF38BDF8),
                emerald = Color(0xFF2DD4BF),
                amber = Color(0xFF818CF8),
                coral = Color(0xFFF43F5E),
                cardBorder = Color(0xFF1E3A5F)
            )
            CockpitThemePreset.AMBER_GOLD -> CockpitAccents(
                cyan = Color(0xFFFBBF24),
                emerald = Color(0xFFF59E0B),
                amber = Color(0xFFFB923C),
                coral = Color(0xFFEF4444),
                cardBorder = Color(0xFF4A3516)
            )
            CockpitThemePreset.CLASSIC_WHITE -> CockpitAccents(
                cyan = Color(0xFFE2E8F0),
                emerald = Color(0xFF38BDF8),
                amber = Color(0xFFFBBF24),
                coral = CoralAlert,
                cardBorder = Color(0xFF334155)
            )
        }
    }

    val colorScheme = if (!darkTheme) {
        CockpitLightColorScheme
    } else {
        when (themePreset) {
            CockpitThemePreset.BRONZE_LUXE -> CockpitDarkColorScheme.copy(
                primary = BronzeGold,
                onPrimary = BronzeDarkInk,
                primaryContainer = Color(0xFF36281C),
                onPrimaryContainer = Color(0xFFF6E3CE),
                secondary = BronzeCopper,
                onSecondary = BronzeWarmWhite,
                secondaryContainer = Color(0xFF281C13),
                onSecondaryContainer = Color(0xFFE8CDB2),
                tertiary = BronzeGoldSoft,
                onTertiary = BronzeDarkInk,
                background = BronzeObsidianBg,
                onBackground = BronzeWarmWhite,
                surface = BronzeSurface,
                onSurface = BronzeWarmWhite,
                surfaceVariant = BronzeSurfaceHigh,
                onSurfaceVariant = BronzeMutedText,
                outline = BronzeCardBorder
            )
            CockpitThemePreset.NEON_CYBER -> CockpitDarkColorScheme
            CockpitThemePreset.SPORT_RED -> CockpitDarkColorScheme.copy(
                primary = accents.cyan,
                primaryContainer = Color(0xFF4A1525),
                background = Color(0xFF0B070C),
                surface = Color(0xFF170E18),
                surfaceVariant = Color(0xFF261627),
                outline = accents.cardBorder
            )
            CockpitThemePreset.ECO_GREEN -> CockpitDarkColorScheme.copy(
                primary = accents.cyan,
                primaryContainer = Color(0xFF0D3B2C),
                background = Color(0xFF050E0B),
                surface = Color(0xFF0C1B16),
                surfaceVariant = Color(0xFF142B23),
                outline = accents.cardBorder
            )
            CockpitThemePreset.OCEAN_BLUE -> CockpitDarkColorScheme.copy(
                primary = accents.cyan,
                onPrimary = Color(0xFF041C2C),
                primaryContainer = Color(0xFF0C3454),
                background = Color(0xFF040A14),
                surface = Color(0xFF0A1628),
                surfaceVariant = Color(0xFF122642),
                outline = accents.cardBorder
            )
            CockpitThemePreset.AMBER_GOLD -> CockpitDarkColorScheme.copy(
                primary = accents.cyan,
                onPrimary = Color(0xFF231600),
                primaryContainer = Color(0xFF422C08),
                background = Color(0xFF0B0804),
                surface = Color(0xFF171209),
                surfaceVariant = Color(0xFF261D0F),
                outline = accents.cardBorder
            )
            CockpitThemePreset.CLASSIC_WHITE -> CockpitDarkColorScheme.copy(
                primary = accents.cyan,
                onPrimary = Color(0xFF0F172A),
                primaryContainer = Color(0xFF1E293B),
                background = Color(0xFF090B10),
                surface = Color(0xFF121620),
                surfaceVariant = Color(0xFF1E2534),
                outline = accents.cardBorder
            )
        }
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

fun CockpitThemePreset.swatchColor(): Color = when (this) {
    CockpitThemePreset.BRONZE_LUXE -> BronzeGold
    CockpitThemePreset.NEON_CYBER -> ElectricCyan
    CockpitThemePreset.SPORT_RED -> Color(0xFFFF4D6D)
    CockpitThemePreset.ECO_GREEN -> Color(0xFF34D399)
    CockpitThemePreset.OCEAN_BLUE -> Color(0xFF38BDF8)
    CockpitThemePreset.AMBER_GOLD -> Color(0xFFFBBF24)
    CockpitThemePreset.CLASSIC_WHITE -> Color(0xFFE2E8F0)
}
