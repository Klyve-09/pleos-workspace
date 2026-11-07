package dev.klyves.pleos.designsystem.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Screen text roles verified against the Pleos settings app in the design catalog.
 * Use inside [PleosTheme]; the underlying guide-based component typography stays available.
 */
object PleosTextStyles {
    val heading: TextStyle
        @Composable
        @ReadOnlyComposable
        get() = MaterialTheme.typography.headlineMedium

    val section: TextStyle
        @Composable
        @ReadOnlyComposable
        get() = MaterialTheme.typography.titleMedium.copy(lineHeight = 48.sp)

    val body: TextStyle
        @Composable
        @ReadOnlyComposable
        get() = MaterialTheme.typography.titleSmall.copy(
            fontWeight = FontWeight.Normal,
            lineHeight = 44.sp,
        )

    val supporting: TextStyle
        @Composable
        @ReadOnlyComposable
        get() = MaterialTheme.typography.bodyMedium.copy(lineHeight = 42.sp)

    val caption: TextStyle
        @Composable
        @ReadOnlyComposable
        get() = MaterialTheme.typography.bodySmall.copy(lineHeight = 36.sp)

    val code: TextStyle
        @Composable
        @ReadOnlyComposable
        get() = MaterialTheme.typography.bodySmall.copy(
            fontFamily = FontFamily.Monospace,
            fontSize = 26.sp,
            lineHeight = 40.sp,
        )
}

/** Shared screen gaps and panel padding, independent of catalog navigation or breakpoints. */
object PleosSpacing {
    val heading = 16.dp
    val paragraph = 24.dp
    val panel = 32.dp
    val section = 40.dp
}
