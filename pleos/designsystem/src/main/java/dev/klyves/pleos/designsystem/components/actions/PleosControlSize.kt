package dev.klyves.pleos.designsystem.components.actions

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Numeric SVG geometry interpreted as dp; see docs/component-sources.md. */
enum class PleosControlSize(val minimumHeight: Dp, val cornerRadius: Dp, val padding: Dp) {
    Large(100.dp, 32.dp, 32.dp),
    Medium(80.dp, 24.dp, 24.dp),
    Small(64.dp, 16.dp, 20.dp),
}
