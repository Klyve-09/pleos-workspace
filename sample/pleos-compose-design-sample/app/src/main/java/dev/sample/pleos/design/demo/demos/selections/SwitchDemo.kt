package dev.sample.pleos.design.demo.demos.selections

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import dev.sample.pleos.design.demo.catalog.ui.BooleanControl
import dev.sample.pleos.design.demo.catalog.ui.DemoWorkbench
import dev.sample.pleos.design.demo.catalog.ui.EventLabel
import dev.klyves.pleos.designsystem.components.selections.PleosSwitch

@Composable
fun SwitchDemo() {
    var checked by rememberSaveable { mutableStateOf(false) }
    var enabled by rememberSaveable { mutableStateOf(true) }

    DemoWorkbench(
        code = """
            var checked by rememberSaveable { mutableStateOf($checked) }
            PleosSwitch(
                label = "음성 안내",
                checked = checked,
                onCheckedChange = { checked = it },
                enabled = $enabled,
            )
        """.trimIndent(),
        onReset = { checked = false; enabled = true },
        preview = {
            PleosSwitch(
                label = "음성 안내",
                checked = checked,
                onCheckedChange = { checked = it },
                enabled = enabled,
                modifier = Modifier.testTag("preview-switch"),
            )
            EventLabel(
                text = "checked = $checked · enabled = $enabled",
                modifier = Modifier.testTag("selection-state"),
            )
        },
        controls = {
            BooleanControl("활성화", enabled, { enabled = it }, "control-enabled")
            BooleanControl("켜짐 상태", checked, { checked = it }, "control-checked")
        },
    )
}
