package dev.klyves.pleos.designsystem.components.selections

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import dev.klyves.pleos.designsystem.theme.PleosTheme

@Composable
fun PleosCheckbox(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = PleosTheme.colors
    val outline = MaterialTheme.colorScheme.outline
    Row(
        modifier.fillMaxWidth().heightIn(min = 72.dp)
            .toggleable(checked, enabled = enabled, role = Role.Checkbox, onValueChange = onCheckedChange)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Canvas(Modifier.size(48.dp).alpha(if (enabled) 1f else .38f)) {
            drawRoundRect(
                color = if (checked) colors.informativeActive else outline,
                cornerRadius = CornerRadius(12.dp.toPx()),
                style = if (checked) androidx.compose.ui.graphics.drawscope.Fill else Stroke(2.dp.toPx()),
            )
            if (checked) {
                val check = Path().apply {
                    moveTo(size.width * .25f, size.height * .51f)
                    lineTo(size.width * .43f, size.height * .69f)
                    lineTo(size.width * .76f, size.height * .34f)
                }
                drawPath(check, Color(0xFF131417), style = Stroke(4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
        Text(label, Modifier.weight(1f).alpha(if (enabled) 1f else .38f), style = MaterialTheme.typography.bodySmall)
    }
}
