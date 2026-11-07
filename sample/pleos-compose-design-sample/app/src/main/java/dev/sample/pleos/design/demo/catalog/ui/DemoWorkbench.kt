package dev.sample.pleos.design.demo.catalog.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import dev.klyves.pleos.designsystem.theme.PleosSpacing
import dev.klyves.pleos.designsystem.theme.PleosTextStyles
import dev.klyves.pleos.designsystem.theme.PleosTheme

@Composable
fun DemoWorkbench(
    code: String,
    onReset: () -> Unit,
    preview: @Composable ColumnScope.() -> Unit,
    controls: @Composable ColumnScope.() -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(PleosSpacing.panel)) {
        BoxWithConstraints {
            val sideBySide = this.maxWidth >= CatalogLayout.panelBreakpoint
            if (sideBySide) {
                Row(horizontalArrangement = Arrangement.spacedBy(PleosSpacing.panel)) {
                    PreviewPanel(Modifier.weight(1f), preview)
                    ControlPanel(Modifier.weight(.75f), onReset, controls)
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(PleosSpacing.panel)) {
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
        Text("미리보기", style = PleosTextStyles.section)
        Column(
            Modifier.fillMaxWidth().heightIn(min = 180.dp).padding(vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(PleosSpacing.panel, Alignment.CenterVertically),
            content = content,
        )
    }
}

@Composable
private fun ControlPanel(modifier: Modifier, onReset: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    WorkbenchPanel(modifier) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("속성", Modifier.weight(1f), style = PleosTextStyles.section)
            OutlinedButton(onClick = onReset, modifier = Modifier.heightIn(min = CatalogLayout.touchTarget).testTag("reset-demo")) {
                Text("기본값 복원", style = PleosTextStyles.caption)
            }
        }
        content()
    }
}

@Composable
private fun WorkbenchPanel(modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(modifier, color = PleosTheme.colors.surface, shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, PleosTheme.colors.border)) {
        Column(Modifier.padding(32.dp), verticalArrangement = Arrangement.spacedBy(PleosSpacing.paragraph), content = content)
    }
}

@Composable
fun ChoiceControl(label: String, options: List<String>, selectedIndex: Int, onSelected: (Int) -> Unit, tag: String) {
    Column(Modifier.fillMaxWidth().testTag(tag), verticalArrangement = Arrangement.spacedBy(PleosSpacing.heading)) {
        Text(label, style = PleosTextStyles.body)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEachIndexed { index, text ->
                FilterChip(selected = selectedIndex == index, onClick = { onSelected(index) },
                    modifier = Modifier.heightIn(min = CatalogLayout.chipTarget).testTag("$tag-$index"),
                    label = { Text(text, style = PleosTextStyles.caption) })
            }
        }
    }
}

@Composable
fun BooleanControl(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit, tag: String) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = CatalogLayout.touchTarget).testTag(tag)
            .toggleable(checked, role = Role.Switch, onValueChange = onCheckedChange),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(label, Modifier.weight(1f), style = PleosTextStyles.body)
        // Reserve the scaled track's space, so its drawing stays clear of the label.
        Box(Modifier.size(88.dp, 56.dp), contentAlignment = Alignment.Center) {
            Switch(checked = checked, onCheckedChange = null, modifier = Modifier.scale(1.6f))
        }
    }
}

@Composable
fun EventLabel(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier.semantics { liveRegion = LiveRegionMode.Polite },
        style = PleosTextStyles.supporting, color = PleosTheme.colors.onSurfaceVariant)
}

@Composable
private fun CodePanel(code: String) {
    val clipboard = LocalClipboardManager.current
    WorkbenchPanel(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("사용 예", Modifier.weight(1f), style = PleosTextStyles.section)
            TextButton(onClick = { clipboard.setText(AnnotatedString(code)) }, modifier = Modifier.heightIn(min = CatalogLayout.touchTarget)) {
                Text("코드 복사", style = PleosTextStyles.caption)
            }
        }
        SelectionContainer {
            Text(code, Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                style = PleosTextStyles.code)
        }
    }
}
