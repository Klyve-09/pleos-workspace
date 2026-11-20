package dev.klyves.pleos.designsystem.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import kotlin.math.max
import kotlin.math.min

/** Material role adaptation; raw Pleos guide colors remain available through PleosTheme.colors. */
private fun materialColors(darkTheme: Boolean): ColorScheme {
    val colors = pleosColors(darkTheme)
    val surfaces = listOf(colors.surface, colors.background, colors.surfaceVariant)
    val accentTarget = if (darkTheme) StaticLight else StaticDark
    val tertiary = readableAccent(colors.informativePositive, accentTarget, surfaces)
    val error = readableAccent(colors.error, accentTarget, surfaces)
    val outline = readableAccent(colors.onSurfaceTertiary, accentTarget, surfaces)
    // Material fixed roles keep the same values across day/night; use the guide's light palette.
    val fixed = pleosColors(darkTheme = false)
    val base = if (darkTheme) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = colors.primary,
        onPrimary = colors.onPrimary,
        primaryContainer = colors.surfaceVariant,
        onPrimaryContainer = colors.onSurface,
        // Material secondary is also used as foreground; a 5% alpha button fill is unsuitable.
        secondary = colors.primary,
        onSecondary = colors.onPrimary,
        secondaryContainer = colors.surfaceVariant,
        onSecondaryContainer = colors.onSurface,
        tertiary = tertiary,
        onTertiary = contentOn(tertiary),
        tertiaryContainer = colors.surfaceAccent,
        onTertiaryContainer = colors.onSurface,
        background = colors.background,
        onBackground = colors.onSurface,
        surface = colors.surface,
        onSurface = colors.onSurface,
        surfaceVariant = colors.surfaceVariant,
        onSurfaceVariant = colors.onSurfaceVariant,
        surfaceTint = colors.primary,
        surfaceDim = if (darkTheme) StaticDark else colors.surfaceAccent,
        surfaceBright = if (darkTheme) colors.surfaceAccent else StaticLight,
        surfaceContainerLowest = if (darkTheme) StaticDark else StaticLight,
        surfaceContainerLow = colors.background,
        surfaceContainer = colors.surfaceVariant,
        surfaceContainerHigh = colors.surfaceAccent,
        surfaceContainerHighest = if (darkTheme) Color(0xFF686A72) else Color(0xFFC7C9CE),
        inverseSurface = colors.primary,
        inverseOnSurface = colors.onPrimary,
        inversePrimary = colors.onPrimary,
        outline = outline,
        outlineVariant = colors.border,
        error = error,
        onError = contentOn(error),
        errorContainer = colors.error.copy(alpha = .12f),
        onErrorContainer = colors.onSurface,
        scrim = StaticDark,
        primaryFixed = fixed.surfaceVariant,
        primaryFixedDim = fixed.surfaceAccent,
        onPrimaryFixed = StaticDark,
        onPrimaryFixedVariant = fixed.primary,
        secondaryFixed = fixed.surfaceVariant,
        secondaryFixedDim = fixed.surfaceAccent,
        onSecondaryFixed = StaticDark,
        onSecondaryFixedVariant = fixed.primary,
        tertiaryFixed = fixed.informativePositive,
        tertiaryFixedDim = lerp(fixed.informativePositive, StaticDark, .10f),
        onTertiaryFixed = StaticLight,
        onTertiaryFixedVariant = StaticLight,
    )
}

/** Preserve the source hue as far as the 4.5:1 foreground contract allows. */
private fun readableAccent(color: Color, target: Color, backgrounds: List<Color>): Color =
    (0..100).asSequence()
        .map { step -> lerp(color, target, step / 100f) }
        .first { candidate -> backgrounds.all { contrastRatio(candidate, it) >= 4.5f } }

private fun contentOn(background: Color): Color =
    if (contrastRatio(StaticDark, background) >= contrastRatio(StaticLight, background)) {
        StaticDark
    } else {
        StaticLight
    }

internal fun contrastRatio(foreground: Color, background: Color): Float {
    val foregroundLuminance = foreground.compositeOver(background).luminance()
    val backgroundLuminance = background.luminance()
    return (max(foregroundLuminance, backgroundLuminance) + .05f) /
        (min(foregroundLuminance, backgroundLuminance) + .05f)
}

private val LightMaterialColors = materialColors(darkTheme = false)
private val DarkMaterialColors = materialColors(darkTheme = true)

internal fun pleosMaterialColors(darkTheme: Boolean): ColorScheme =
    if (darkTheme) DarkMaterialColors else LightMaterialColors
