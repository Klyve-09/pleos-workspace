package dev.klyves.pleos.designsystem.components.actions

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import dev.klyves.pleos.designsystem.theme.PleosTheme

/** Icon-only Basic control using the same dimensions and colors as [PleosButton]. */
@Composable
fun PleosIconButton(
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: PleosControlSize = PleosControlSize.Medium,
    selected: Boolean? = null,
    content: @Composable () -> Unit,
) {
    val colors = PleosTheme.colors
    Surface(
        onClick = onClick,
        modifier = modifier.size(size.minimumHeight).semantics {
            this.contentDescription = contentDescription
            selected?.let { this.selected = it }
        },
        shape = RoundedCornerShape(size.cornerRadius),
        color = if (selected == true) colors.primary else colors.buttonBasic,
        contentColor = if (selected == true) colors.onPrimary else colors.onSurface,
    ) {
        Box(contentAlignment = Alignment.Center) { content() }
    }
}
