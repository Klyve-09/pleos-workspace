package dev.klyves.pleos.designsystem.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import org.junit.Assert.assertTrue
import org.junit.Assert.assertEquals
import org.junit.Test

class PleosColorSchemeTest {
    @Test fun lightThemeContentPairsMeetPleosContrast() = verifyContentPairs(dark = false)
    @Test fun darkThemeContentPairsMeetPleosContrast() = verifyContentPairs(dark = true)
    @Test fun lightThemeAccentsRemainReadableOnContentSurfaces() = verifyAccents(dark = false)
    @Test fun darkThemeAccentsRemainReadableOnContentSurfaces() = verifyAccents(dark = true)

    @Test fun fixedRolesRemainConstantAcrossDayAndNight() {
        val light = pleosMaterialColors(darkTheme = false)
        val dark = pleosMaterialColors(darkTheme = true)
        assertEquals(
            listOf(light.primaryFixed, light.primaryFixedDim, light.onPrimaryFixed, light.onPrimaryFixedVariant,
                light.secondaryFixed, light.secondaryFixedDim, light.onSecondaryFixed, light.onSecondaryFixedVariant,
                light.tertiaryFixed, light.tertiaryFixedDim, light.onTertiaryFixed, light.onTertiaryFixedVariant),
            listOf(dark.primaryFixed, dark.primaryFixedDim, dark.onPrimaryFixed, dark.onPrimaryFixedVariant,
                dark.secondaryFixed, dark.secondaryFixedDim, dark.onSecondaryFixed, dark.onSecondaryFixedVariant,
                dark.tertiaryFixed, dark.tertiaryFixedDim, dark.onTertiaryFixed, dark.onTertiaryFixedVariant),
        )
    }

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
            "primaryFixed" to (c.onPrimaryFixed to c.primaryFixed),
            "primaryFixedDim" to (c.onPrimaryFixed to c.primaryFixedDim),
            "primaryFixedVariant" to (c.onPrimaryFixedVariant to c.primaryFixed),
            "primaryFixedDimVariant" to (c.onPrimaryFixedVariant to c.primaryFixedDim),
            "secondaryFixed" to (c.onSecondaryFixed to c.secondaryFixed),
            "secondaryFixedDim" to (c.onSecondaryFixed to c.secondaryFixedDim),
            "secondaryFixedVariant" to (c.onSecondaryFixedVariant to c.secondaryFixed),
            "secondaryFixedDimVariant" to (c.onSecondaryFixedVariant to c.secondaryFixedDim),
            "tertiaryFixed" to (c.onTertiaryFixed to c.tertiaryFixed),
            "tertiaryFixedDim" to (c.onTertiaryFixed to c.tertiaryFixedDim),
            "tertiaryFixedVariant" to (c.onTertiaryFixedVariant to c.tertiaryFixed),
            "tertiaryFixedDimVariant" to (c.onTertiaryFixedVariant to c.tertiaryFixedDim),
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
