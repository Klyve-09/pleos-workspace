package dev.sample.pleos.design.demo.catalog.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Presentation of the lab itself; component previews keep their guide-based theme and dimensions. */
internal object CatalogTypography {
    val heading: TextStyle
        @Composable @ReadOnlyComposable get() = MaterialTheme.typography.headlineMedium
    val section: TextStyle
        @Composable @ReadOnlyComposable get() = MaterialTheme.typography.titleMedium.copy(lineHeight = 48.sp)
    val body: TextStyle
        @Composable @ReadOnlyComposable get() = MaterialTheme.typography.titleSmall.copy(
            fontWeight = FontWeight.Normal, lineHeight = 44.sp,
        )
    val supporting: TextStyle
        @Composable @ReadOnlyComposable get() = MaterialTheme.typography.bodyMedium.copy(lineHeight = 42.sp)
    val caption: TextStyle
        @Composable @ReadOnlyComposable get() = MaterialTheme.typography.bodySmall.copy(lineHeight = 36.sp)
    val code: TextStyle
        @Composable @ReadOnlyComposable get() = MaterialTheme.typography.bodySmall.copy(
            fontFamily = FontFamily.Monospace, fontSize = 26.sp, lineHeight = 40.sp,
        )
}

internal object CatalogLayout {
    val iconSize = 48.dp
    val touchTarget = 80.dp
    val chipTarget = 80.dp
    val headingGap = 16.dp
    val paragraphGap = 24.dp
    val panelGap = 32.dp
    val sectionGap = 40.dp
    val sidebarWidth = 360.dp
    val sidebarBreakpoint = 1280.dp
    val twoColumnBreakpoint = 1600.dp
    val panelBreakpoint = 1280.dp
}
