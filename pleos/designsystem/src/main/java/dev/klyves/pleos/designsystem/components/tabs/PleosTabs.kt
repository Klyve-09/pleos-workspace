package dev.klyves.pleos.designsystem.components.tabs

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import dev.klyves.pleos.designsystem.theme.PleosTheme

/** Content tabs. The row scrolls in narrow application windows. */
@Composable
fun PleosTabs(
    items: List<String>,
    selectedIndex: Int,
    onSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    require(items.isNotEmpty() && selectedIndex in items.indices)
    val colors = PleosTheme.colors
    Surface(modifier = modifier, color = colors.neutral, shape = RoundedCornerShape(24.dp)) {
        Row(
            Modifier.horizontalScroll(rememberScrollState()).selectableGroup().padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items.forEachIndexed { index, label ->
                val selected = index == selectedIndex
                Surface(
                    modifier = Modifier.heightIn(min = 84.dp).selectable(
                        selected = selected, role = Role.Tab, onClick = { onSelected(index) },
                    ),
                    color = if (selected) colors.surface else Color.Transparent,
                    contentColor = if (selected) colors.onSurface else colors.onSurfaceVariant,
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Box(Modifier.padding(horizontal = 24.dp, vertical = 12.dp), contentAlignment = Alignment.Center) {
                        Text(label, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}
