package dev.sample.pleos.design.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import dev.sample.pleos.design.ui.R

/**
 * Guide-based sample tokens, transcribed from the public Pleos design guide.
 * This is an independent Compose implementation, not an official Pleos library or a remote
 * Figma-node export. Printed aliases resolve most colors; Basic button colors follow the more
 * specific button SVG, with an explicit dark-mode adaptation where the guide tables conflict.
 * See docs/design-tokens.md for sources and explicit adaptation decisions.
 */
@Immutable
data class PleosColors(
    val background: Color,
    val surface: Color,
    val surfaceVariant: Color,
    val onSurface: Color,
    val onSurfaceVariant: Color,
    val primary: Color,
    val onPrimary: Color,
    val neutral: Color,
    val onNeutral: Color,
    val border: Color,
    val error: Color,
    val onError: Color,
    val backgroundSecondary: Color,
    val backgroundPopup: Color,
    val surfaceLow: Color,
    val surfaceAccent: Color,
    val onSurfaceTertiary: Color,
    val onSurfaceDisabled: Color,
    val buttonBasic: Color,
    val buttonBasicPressed: Color,
    val buttonBasicDisabled: Color,
    val buttonFilledPressed: Color,
    val buttonFilledDisabled: Color,
    val informativeActive: Color,
    val informativePositive: Color,
    val informativeAutonomousDriving: Color,
)

private val StaticDark = Color(0xFF131417)
private val StaticLight = Color.White

// Index order matches basic_00, 50, 100, 200, 300, 400, 500, 600, 700, 800, 900.
private val LightScale = listOf(
    Color(0xFFFFFFFF), Color(0xFFF7F8FA), Color(0xFFEDEEF2), Color(0xFFE0E1E6),
    Color(0xFFC7C9CE), Color(0xFFA4A8AE), Color(0xFF686A72), Color(0xFF44464E),
    Color(0xFF313236), Color(0xFF1D1E21), Color(0xFF131417),
)
private val DarkScale = listOf(
    Color(0xFF131417), Color(0xFF1D1E21), Color(0xFF313236), Color(0xFF44464E),
    Color(0xFF686A72), Color(0xFFA4A8AE), Color(0xFFC7C9CE), Color(0xFFE0E1E6),
    Color(0xFFEDEEF2), Color(0xFFF7F8FA), Color(0xFFFFFFFF),
)

private fun guideColors(darkTheme: Boolean): PleosColors {
    val scale = if (darkTheme) DarkScale else LightScale
    val text = if (darkTheme) StaticLight else StaticDark
    // These counterintuitive theme directions are printed in the official alpha scale tables.
    val alphaDark = if (darkTheme) StaticDark else StaticLight
    val alphaLight = if (darkTheme) StaticLight else StaticDark
    return PleosColors(
        background = scale[1], // background_primary -> basic_50
        surface = if (darkTheme) scale[1] else scale[0], // surface_basic
        surfaceVariant = scale[2], // surface_high
        onSurface = text,
        onSurfaceVariant = text.copy(alpha = .84f),
        primary = scale[7], // button_filled_enabled -> basic_600
        onPrimary = if (darkTheme) StaticDark else StaticLight,
        // Neutral and border are sample role adapters, not additional official token names.
        neutral = text.copy(alpha = .05f), // Basic SVG Light; inverse text color for Dark.
        onNeutral = text,
        border = scale[3],
        error = if (darkTheme) Color(0xFFFF4C28) else Color(0xFFFE3D16),
        onError = StaticDark,
        backgroundSecondary = scale[0],
        backgroundPopup = if (darkTheme) scale[2] else scale[0],
        surfaceLow = if (darkTheme) scale[0] else scale[1],
        surfaceAccent = scale[3],
        onSurfaceTertiary = text.copy(alpha = .64f),
        onSurfaceDisabled = text.copy(alpha = .32f),
        buttonBasic = text.copy(alpha = .05f),
        buttonBasicPressed = text.copy(alpha = .10f),
        buttonBasicDisabled = alphaLight.copy(alpha = .20f),
        buttonFilledPressed = if (darkTheme) scale[6] else scale[8],
        buttonFilledDisabled = alphaDark.copy(alpha = .05f),
        informativeActive = if (darkTheme) Color(0xFF00E074) else Color(0xFF02C265),
        informativePositive = if (darkTheme) Color(0xFF0082FF) else Color(0xFF0064FF),
        informativeAutonomousDriving = if (darkTheme) Color(0xFF6A57FF) else Color(0xFF5A46FA),
    )
}

private val LightPleosColors = guideColors(darkTheme = false)
private val DarkPleosColors = guideColors(darkTheme = true)
private val LocalPleosColors = staticCompositionLocalOf { LightPleosColors }

@OptIn(ExperimentalTextApi::class)
private fun astaFont(weight: Int) = Font(
    resId = R.font.asta_sans_variable,
    weight = FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
)

/** Bundled Korean/Latin Asta Sans; each declared weight selects the actual variable-font axis. */
val AstaSans = FontFamily(
    astaFont(300), astaFont(400), astaFont(500), astaFont(600), astaFont(700), astaFont(800),
)

private fun guideText(size: Int, lineHeight: Int, weight: FontWeight) = TextStyle(
    fontFamily = AstaSans,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = lineHeight.sp,
    letterSpacing = 0.sp,
)

// Guide font sizes and line heights are interpreted as sp; Material role mappings are sample choices.
private val PleosTypography = Typography(
    displayLarge = guideText(60, 80, FontWeight.Bold),
    displayMedium = guideText(56, 72, FontWeight.Bold),
    displaySmall = guideText(48, 64, FontWeight.Bold),
    headlineLarge = guideText(60, 80, FontWeight.Bold),
    headlineMedium = guideText(56, 72, FontWeight.Bold),
    headlineSmall = guideText(48, 64, FontWeight.Bold),
    titleLarge = guideText(40, 52, FontWeight.Bold),
    titleMedium = guideText(36, 44, FontWeight.Bold),
    titleSmall = guideText(32, 40, FontWeight.Bold),
    bodyLarge = guideText(30, 38, FontWeight.Normal),
    bodyMedium = guideText(28, 36, FontWeight.Normal),
    bodySmall = guideText(26, 34, FontWeight.Normal),
    labelLarge = guideText(24, 28, FontWeight.Normal),
    labelMedium = guideText(24, 28, FontWeight.Normal),
    labelSmall = guideText(20, 24, FontWeight.Normal),
)

object PleosTheme {
    val colors: PleosColors
        @Composable
        @ReadOnlyComposable
        get() = LocalPleosColors.current

    val typography: Typography
        @Composable
        @ReadOnlyComposable
        get() = MaterialTheme.typography
}

@Composable
fun PleosTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colors = if (darkTheme) DarkPleosColors else LightPleosColors
    val materialColors = if (darkTheme) darkColorScheme() else lightColorScheme()
    CompositionLocalProvider(LocalPleosColors provides colors) {
        MaterialTheme(
            colorScheme = materialColors.copy(
                primary = colors.primary,
                onPrimary = colors.onPrimary,
                primaryContainer = colors.surfaceVariant,
                onPrimaryContainer = colors.onSurface,
                secondary = colors.neutral,
                onSecondary = colors.onNeutral,
                secondaryContainer = colors.surfaceVariant,
                onSecondaryContainer = colors.onSurface,
                tertiary = colors.informativePositive,
                onTertiary = StaticLight,
                tertiaryContainer = colors.surfaceAccent,
                onTertiaryContainer = colors.onSurface,
                background = colors.background,
                onBackground = colors.onSurface,
                surface = colors.surface,
                onSurface = colors.onSurface,
                surfaceVariant = colors.surfaceVariant,
                onSurfaceVariant = colors.onSurfaceVariant,
                surfaceTint = colors.primary,
                inverseSurface = colors.primary,
                inverseOnSurface = colors.onPrimary,
                inversePrimary = colors.onSurface,
                outline = colors.border,
                outlineVariant = colors.border,
                error = colors.error,
                onError = colors.onError,
                errorContainer = colors.error.copy(alpha = .12f),
                onErrorContainer = colors.onSurface,
                scrim = StaticDark,
            ),
            typography = PleosTypography,
            content = content,
        )
    }
}
