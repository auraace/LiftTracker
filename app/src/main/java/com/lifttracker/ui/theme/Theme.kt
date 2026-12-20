package com.lifttracker.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/*
 * High-contrast palette tuned for bright gym lighting and quick glances:
 * a warm amber accent on near-black (dark) or warm white (light) surfaces.
 * Dynamic color is intentionally off so contrast is predictable on every device.
 */

private val DarkColors = darkColorScheme(
    primary = Color(0xFFFFB45C),
    onPrimary = Color(0xFF3D2200),
    primaryContainer = Color(0xFF5A3300),
    onPrimaryContainer = Color(0xFFFFDDB8),
    secondary = Color(0xFF9CCBFF),
    onSecondary = Color(0xFF00325A),
    secondaryContainer = Color(0xFF1C3A57),
    onSecondaryContainer = Color(0xFFD1E4FF),
    tertiary = Color(0xFF7ED9A6),
    onTertiary = Color(0xFF003920),
    tertiaryContainer = Color(0xFF16422C),
    onTertiaryContainer = Color(0xFF9AF6C0),
    background = Color(0xFF111214),
    onBackground = Color(0xFFEDEDEF),
    surface = Color(0xFF111214),
    onSurface = Color(0xFFEDEDEF),
    surfaceVariant = Color(0xFF2A2C31),
    onSurfaceVariant = Color(0xFFC4C6CD),
    surfaceContainerLow = Color(0xFF17181B),
    surfaceContainer = Color(0xFF1C1D21),
    surfaceContainerHigh = Color(0xFF24262A),
    surfaceContainerHighest = Color(0xFF2E3035),
    outline = Color(0xFF8D9098),
    outlineVariant = Color(0xFF41444A),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF8A4B00),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDCBE),
    onPrimaryContainer = Color(0xFF2C1600),
    secondary = Color(0xFF00609E),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD1E4FF),
    onSecondaryContainer = Color(0xFF001D34),
    tertiary = Color(0xFF006D41),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFF96F7BC),
    onTertiaryContainer = Color(0xFF002111),
    background = Color(0xFFFCFAF8),
    onBackground = Color(0xFF1B1B1D),
    surface = Color(0xFFFCFAF8),
    onSurface = Color(0xFF1B1B1D),
    surfaceVariant = Color(0xFFE6E2DE),
    onSurfaceVariant = Color(0xFF45464C),
    surfaceContainerLow = Color(0xFFF6F3F0),
    surfaceContainer = Color(0xFFF0EDEA),
    surfaceContainerHigh = Color(0xFFEAE7E4),
    surfaceContainerHighest = Color(0xFFE4E1DE),
    outline = Color(0xFF75777E),
    outlineVariant = Color(0xFFC5C6CD),
)

private val Base = Typography()

/** Slightly larger titles/body than M3 defaults for arm's-length reading. */
val AppTypography = Base.copy(
    titleLarge = Base.titleLarge.copy(fontWeight = FontWeight.SemiBold),
    titleMedium = Base.titleMedium.copy(fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold),
    titleSmall = Base.titleSmall.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = Base.bodyLarge.copy(fontSize = 17.sp, lineHeight = 24.sp),
    bodyMedium = Base.bodyMedium.copy(fontSize = 15.sp, lineHeight = 21.sp),
    labelSmall = Base.labelSmall.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp),
)

/** Tabular (fixed-width) digits so weights line up vertically across rows. */
fun TextStyle.tabular(): TextStyle = copy(fontFeatureSettings = "tnum")

/**
 * True-black variant for OLED panels: pure-black background with stepped near-black
 * containers so cards, sheets and dialogs still read as separate layers.
 */
private val BlackColors = DarkColors.copy(
    background = Color.Black,
    surface = Color.Black,
    surfaceVariant = Color(0xFF222327),
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF0C0C0D),   // bottom sheets
    surfaceContainer = Color(0xFF121214),
    surfaceContainerHigh = Color(0xFF1A1B1E),  // lift & session cards
    surfaceContainerHighest = Color(0xFF242529),
    outlineVariant = Color(0xFF34363B),
)

/**
 * @param darkTheme dark palette when true (resolved from [com.lifttracker.domain.model.ThemeMode]).
 * @param pureBlack use the OLED true-black variant of the dark palette (ignored in light mode).
 */
@Composable
fun LiftTrackerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    pureBlack: Boolean = false,
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = when {
            !darkTheme -> LightColors
            pureBlack -> BlackColors
            else -> DarkColors
        },
        typography = AppTypography,
        content = content,
    )
}

/**
 * Line colour for single-series charts. Separate from `primary` because the bright UI amber
 * sits above the lightness band a data mark should use on dark surfaces. Both values pass
 * 3:1 contrast against every card surface (light, dark and true black).
 */
@Composable
@ReadOnlyComposable
fun chartLineColor(): Color =
    if (MaterialTheme.colorScheme.background.luminance() < 0.5f) Color(0xFFD98326) else Color(0xFF8A4B00)
