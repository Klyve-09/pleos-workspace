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
import dev.klyves.pleos.designsystem.components.selections.PleosCheckbox

@Composable
fun CheckboxDemo() {
    var checked by rememberSaveable { mutableStateOf(false) }
    var enabled by rememberSaveable { mutableStateOf(true) }

    DemoWorkbench(
        code = """
            var checked by rememberSaveable { mutableStateOf($checked) }
            PleosCheckbox(
                label = "주행 알림 받기",
                checked = checked,
                onCheckedChange = { checked = it },
                enabled = $enabled,
            )
        """.trimIndent(),
        onReset = { checked = false; enabled = true },
        preview = {
            PleosCheckbox(
                label = "주행 알림 받기",
                checked = checked,
                onCheckedChange = { checked = it },
                enabled = enabled,
                modifier = Modifier.testTag("preview-checkbox"),
            )
            EventLabel(
                text = "checked = $checked · enabled = $enabled",
                modifier = Modifier.testTag("selection-state"),
            )
        },
        controls = {
            BooleanControl("활성화", enabled, { enabled = it }, "control-enabled")
            BooleanControl("선택 상태", checked, { checked = it }, "control-checked")
        },
    )
}
