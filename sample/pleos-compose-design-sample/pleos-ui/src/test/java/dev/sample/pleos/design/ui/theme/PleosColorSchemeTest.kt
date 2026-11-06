package dev.sample.pleos.design.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import org.junit.Assert.assertTrue
import org.junit.Test

class PleosColorSchemeTest {
    @Test fun lightThemeContentPairsMeetPleosContrast() = verifyContentPairs(dark = false)
    @Test fun darkThemeContentPairsMeetPleosContrast() = verifyContentPairs(dark = true)
    @Test fun lightThemeAccentsRemainReadableOnContentSurfaces() = verifyAccents(dark = false)
    @Test fun darkThemeAccentsRemainReadableOnContentSurfaces() = verifyAccents(dark = true)

    private fun verifyContentPairs(dark: Boolean) {
        val c = pleosMaterialColors(dark)
        listOf(
            "primary" to (c.onPrimary to c.primary),
            "secondary" to (c.onSecondary to c.secondary),
            "tertiary" to (c.onTertiary to c.tertiary),
            "error" to (c.onError to c.error),
            "primaryContainer" to (c.onPrimaryContainer to c.primaryContainer),
            "secondaryContainer" to (c.onSecondaryContainer to c.secondaryContainer),
            "tertiaryContainer" to (c.onTertiaryContainer to c.tertiaryContainer),
            "errorContainer" to (c.onErrorContainer to c.errorContainer.compositeOver(c.surface)),
            "background" to (c.onBackground to c.background),
            "surface" to (c.onSurface to c.surface),
            "surfaceVariant" to (c.onSurfaceVariant to c.surfaceVariant),
            "surfaceContainerHighest" to (c.onSurface to c.surfaceContainerHighest),
            "inverseSurface" to (c.inverseOnSurface to c.inverseSurface),
            "inversePrimary" to (c.inversePrimary to c.inverseSurface),
        ).forEach { (name, pair) -> assertContrast("dark=$dark $name", pair.first, pair.second) }
    }

    private fun verifyAccents(dark: Boolean) {
        val c = pleosMaterialColors(dark)
        listOf(c.surface, c.background, c.surfaceVariant).forEach { surface ->
            assertContrast("dark=$dark error foreground", c.error, surface)
            assertContrast("dark=$dark tertiary foreground", c.tertiary, surface)
            assertContrast("dark=$dark outline", c.outline, surface)
        }
    }

    private fun assertContrast(name: String, foreground: Color, background: Color) {
        val ratio = contrastRatio(foreground, background)
        assertTrue("$name contrast=$ratio; expected at least 4.5:1", ratio >= 4.5f)
    }
}
