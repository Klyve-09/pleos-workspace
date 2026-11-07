package dev.klyves.pleos.designsystem.components.layout

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.klyves.pleos.designsystem.theme.PleosTheme

/** Sample content container, not the Pleos system window bar. */
@Composable
fun PleosPanel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val colors = PleosTheme.colors
    Surface(modifier, color = colors.surface, shape = RoundedCornerShape(32.dp), border = BorderStroke(1.dp, colors.border)) {
        Column(Modifier.padding(28.dp), verticalArrangement = Arrangement.spacedBy(24.dp), content = content)
    }
}
