package dev.pleosws.ganeunjung.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import dev.pleosws.designsystem.theme.PleosTheme

/** App entry point for the independently owned, guide-based Expressive design system. */
@Composable
fun GaneunjungTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    PleosTheme(darkTheme = darkTheme, content = content)
}
