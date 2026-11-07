package dev.klyves.pleos.designsystem.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp
import dev.klyves.pleos.designsystem.R

private val LocalPleosColors = staticCompositionLocalOf { pleosColors(darkTheme = false) }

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

// Guide font sizes and line heights are interpreted as sp; Material role mappings are library choices.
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
    displayLargeEmphasized = guideText(60, 80, FontWeight.ExtraBold),
    displayMediumEmphasized = guideText(56, 72, FontWeight.ExtraBold),
    displaySmallEmphasized = guideText(48, 64, FontWeight.ExtraBold),
    headlineLargeEmphasized = guideText(60, 80, FontWeight.ExtraBold),
    headlineMediumEmphasized = guideText(56, 72, FontWeight.ExtraBold),
    headlineSmallEmphasized = guideText(48, 64, FontWeight.ExtraBold),
    titleLargeEmphasized = guideText(40, 52, FontWeight.ExtraBold),
    titleMediumEmphasized = guideText(36, 44, FontWeight.ExtraBold),
    titleSmallEmphasized = guideText(32, 40, FontWeight.ExtraBold),
    bodyLargeEmphasized = guideText(30, 38, FontWeight.Bold),
    bodyMediumEmphasized = guideText(28, 36, FontWeight.Bold),
    bodySmallEmphasized = guideText(26, 34, FontWeight.Bold),
    labelLargeEmphasized = guideText(24, 28, FontWeight.Medium),
    labelMediumEmphasized = guideText(24, 28, FontWeight.Medium),
    labelSmallEmphasized = guideText(20, 24, FontWeight.Medium),
)

// Reuse the existing guide-based control radii for the Material shape roles.
private val PleosShapes = Shapes(
    extraSmall = RoundedCornerShape(16.dp),
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(24.dp),
    large = RoundedCornerShape(32.dp),
    extraLarge = RoundedCornerShape(32.dp),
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

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PleosTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colors = pleosColors(darkTheme)
    CompositionLocalProvider(LocalPleosColors provides colors) {
        MaterialExpressiveTheme(
            colorScheme = pleosMaterialColors(darkTheme),
            typography = PleosTypography,
            shapes = PleosShapes,
            // Start with restrained motion; expressive transitions are reviewed per component.
            motionScheme = MotionScheme.standard(),
            content = content,
        )
    }
}
