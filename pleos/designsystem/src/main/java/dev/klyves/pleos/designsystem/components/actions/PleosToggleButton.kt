package dev.klyves.pleos.designsystem.components.actions

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import dev.klyves.pleos.designsystem.theme.PleosTheme

@Composable
fun PleosToggleButton(
    text: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    size: PleosControlSize = PleosControlSize.Medium,
) {
    val colors = PleosTheme.colors
    Surface(
        modifier = modifier.heightIn(min = size.minimumHeight).alpha(if (enabled) 1f else .38f)
            .toggleable(checked, enabled = enabled, role = Role.Checkbox, onValueChange = onCheckedChange),
        color = if (checked) colors.surface else colors.neutral,
        contentColor = colors.onSurface,
        shape = RoundedCornerShape(size.cornerRadius),
        shadowElevation = if (checked) 4.dp else 0.dp,
    ) {
        Box(Modifier.padding(horizontal = size.padding, vertical = 14.dp), contentAlignment = Alignment.Center) {
            Text(text, style = MaterialTheme.typography.labelLarge)
        }
    }
}
