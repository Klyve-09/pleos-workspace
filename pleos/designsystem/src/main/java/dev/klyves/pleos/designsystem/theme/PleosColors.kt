package dev.klyves.pleos.designsystem.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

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

internal val StaticDark = Color(0xFF131417)
internal val StaticLight = Color.White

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

internal fun pleosColors(darkTheme: Boolean): PleosColors =
    if (darkTheme) DarkPleosColors else LightPleosColors
