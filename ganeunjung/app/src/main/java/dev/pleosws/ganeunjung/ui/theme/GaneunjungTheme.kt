package dev.pleosws.ganeunjung.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.pleosws.ganeunjung.R

// Adapted from the independent Pleos Compose design sample. The sample translates
// public guide colors and SVG geometry into Compose; it is not an official UI SDK.
private val Ink = Color(0xFF131417)
private val LightBackground = Color(0xFFF7F8FA)
private val DarkBackground = Color(0xFF1D1E21)

private val LightColors = lightColorScheme(
    primary = Color(0xFF44464E),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEDEEF2),
    onPrimaryContainer = Ink,
    secondary = Color(0xFFEDEEF2),
    onSecondary = Ink,
    secondaryContainer = Color(0xFFEDEEF2),
    onSecondaryContainer = Ink,
    tertiary = Color(0xFF0064FF),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFE0E1E6),
    onTertiaryContainer = Ink,
    background = LightBackground,
    onBackground = Ink,
    surface = Color.White,
    onSurface = Ink,
    surfaceVariant = Color(0xFFEDEEF2),
    onSurfaceVariant = Ink.copy(alpha = 0.84f),
    surfaceTint = Color(0xFF44464E),
    surfaceDim = Color(0xFFE0E1E6),
    surfaceBright = Color.White,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = LightBackground,
    surfaceContainer = Color(0xFFEDEEF2),
    surfaceContainerHigh = Color(0xFFE0E1E6),
    surfaceContainerHighest = Color(0xFFC7C9CE),
    inverseSurface = Color(0xFF44464E),
    inverseOnSurface = Color.White,
    inversePrimary = Color(0xFFE0E1E6),
    outline = Color(0xFFA4A8AE),
    outlineVariant = Color(0xFFE0E1E6),
    error = Color(0xFFFE3D16),
    onError = Ink,
    errorContainer = Color(0xFFFE3D16).copy(alpha = 0.12f),
    onErrorContainer = Ink,
    scrim = Ink,
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFE0E1E6),
    onPrimary = Ink,
    primaryContainer = Color(0xFF313236),
    onPrimaryContainer = Color.White,
    secondary = Color(0xFF313236),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF313236),
    onSecondaryContainer = Color.White,
    tertiary = Color(0xFF0082FF),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFF44464E),
    onTertiaryContainer = Color.White,
    background = DarkBackground,
    onBackground = Color.White,
    surface = DarkBackground,
    onSurface = Color.White,
    surfaceVariant = Color(0xFF313236),
    onSurfaceVariant = Color.White.copy(alpha = 0.84f),
    surfaceTint = Color(0xFFE0E1E6),
    surfaceDim = Ink,
    surfaceBright = Color(0xFF44464E),
    surfaceContainerLowest = Ink,
    surfaceContainerLow = DarkBackground,
    surfaceContainer = Color(0xFF313236),
    surfaceContainerHigh = Color(0xFF44464E),
    surfaceContainerHighest = Color(0xFF686A72),
    inverseSurface = Color(0xFFE0E1E6),
    inverseOnSurface = Ink,
    inversePrimary = Color(0xFF44464E),
    outline = Color(0xFFA4A8AE),
    outlineVariant = Color(0xFF44464E),
    error = Color(0xFFFF4C28),
    onError = Ink,
    errorContainer = Color(0xFFFF4C28).copy(alpha = 0.12f),
    onErrorContainer = Color.White,
    scrim = Ink,
)

@OptIn(ExperimentalTextApi::class)
private fun astaFont(weight: Int) = Font(
    resId = R.font.asta_sans_variable,
    weight = FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
)

private val AstaSans = FontFamily(
    astaFont(400),
    astaFont(500),
    astaFont(700),
)

private fun guideText(size: Int, lineHeight: Int, weight: FontWeight) = TextStyle(
    fontFamily = AstaSans,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = lineHeight.sp,
    letterSpacing = 0.sp,
)

// The Pleos design sample interprets guide sizes and line heights as sp, keeping
// system font scaling available. Material role mappings are app choices.
private val GaneunjungTypography = Typography(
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
    labelLarge = guideText(24, 28, FontWeight.Medium),
    labelMedium = guideText(24, 28, FontWeight.Normal),
    labelSmall = guideText(20, 24, FontWeight.Normal),
)

private val GaneunjungShapes = Shapes(
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(24.dp),
    large = RoundedCornerShape(32.dp),
)

@Composable
fun GaneunjungTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = GaneunjungTypography,
        shapes = GaneunjungShapes,
        content = content,
    )
}
