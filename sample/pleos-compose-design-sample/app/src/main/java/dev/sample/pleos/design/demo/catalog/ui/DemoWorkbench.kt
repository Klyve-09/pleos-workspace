package dev.sample.pleos.design.demo.catalog.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.sample.pleos.design.ui.theme.PleosTheme

@Composable
fun DemoWorkbench(
    code: String,
    onReset: () -> Unit,
    preview: @Composable ColumnScope.() -> Unit,
    controls: @Composable ColumnScope.() -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
        BoxWithConstraints {
            val sideBySide = this.maxWidth >= 960.dp
            if (sideBySide) {
                Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                    PreviewPanel(Modifier.weight(1f), preview)
                    ControlPanel(Modifier.weight(.75f), onReset, controls)
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
                    PreviewPanel(Modifier.fillMaxWidth(), preview)
                    ControlPanel(Modifier.fillMaxWidth(), onReset, controls)
                }
            }
        }
        CodePanel(code)
    }
}

@Composable
private fun PreviewPanel(modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    WorkbenchPanel(modifier) {
        Text("미리보기", style = MaterialTheme.typography.titleSmall.copy(fontSize = 26.sp, lineHeight = 34.sp))
        Column(
            Modifier.fillMaxWidth().heightIn(min = 180.dp).padding(vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterVertically),
            content = content,
        )
    }
}

@Composable
private fun ControlPanel(modifier: Modifier, onReset: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    WorkbenchPanel(modifier) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("속성", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall.copy(fontSize = 26.sp, lineHeight = 34.sp))
            OutlinedButton(onClick = onReset, modifier = Modifier.testTag("reset-demo")) {
                Text("기본값 복원", fontSize = 18.sp)
            }
        }
        content()
    }
}

@Composable
private fun WorkbenchPanel(modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(modifier, color = PleosTheme.colors.surface, shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, PleosTheme.colors.border)) {
        Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp), content = content)
    }
}

@Composable
fun ChoiceControl(label: String, options: List<String>, selectedIndex: Int, onSelected: (Int) -> Unit, tag: String) {
    Column(Modifier.fillMaxWidth().testTag(tag), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEachIndexed { index, text ->
                FilterChip(selected = selectedIndex == index, onClick = { onSelected(index) },
                    modifier = Modifier.testTag("$tag-$index"),
                    label = { Text(text, fontSize = 18.sp, lineHeight = 26.sp) })
            }
        }
    }
}

@Composable
fun BooleanControl(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit, tag: String) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag(tag)
            .toggleable(checked, role = Role.Switch, onValueChange = onCheckedChange),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.labelSmall)
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
fun EventLabel(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier.semantics { liveRegion = LiveRegionMode.Polite },
        style = MaterialTheme.typography.labelSmall, color = PleosTheme.colors.onSurfaceVariant)
}

@Composable
private fun CodePanel(code: String) {
    val clipboard = LocalClipboardManager.current
    WorkbenchPanel(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("사용 예", Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
            TextButton(onClick = { clipboard.setText(AnnotatedString(code)) }) {
                Text("코드 복사", fontSize = 18.sp)
            }
        }
        SelectionContainer {
            Text(code, Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                fontFamily = FontFamily.Monospace, fontSize = 16.sp, lineHeight = 25.sp)
        }
    }
}
