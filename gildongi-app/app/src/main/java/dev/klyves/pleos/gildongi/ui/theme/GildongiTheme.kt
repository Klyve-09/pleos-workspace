package dev.klyves.pleos.gildongi.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import dev.klyves.pleos.designsystem.theme.PleosTheme

/** App entry point for the independently owned, guide-based Expressive design system. */
@Composable
fun GildongiTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    PleosTheme(darkTheme = darkTheme, content = content)
}
