package dev.sample.pleos.design.demo.demos.actions

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import dev.sample.pleos.design.demo.catalog.ui.BooleanControl
import dev.sample.pleos.design.demo.catalog.ui.ChoiceControl
import dev.sample.pleos.design.demo.catalog.ui.DemoWorkbench
import dev.sample.pleos.design.demo.catalog.ui.EventLabel
import dev.klyves.pleos.designsystem.components.actions.PleosControlSize
import dev.klyves.pleos.designsystem.components.actions.PleosToggleButton

@Composable
fun ToggleButtonDemo() {
    var sizeIndex by rememberSaveable { mutableIntStateOf(1) }
    var enabled by rememberSaveable { mutableStateOf(true) }
    var checked by rememberSaveable { mutableStateOf(false) }
    var lastEvent by rememberSaveable { mutableStateOf("토글 버튼을 눌러보세요.") }
    val size = PleosControlSize.entries[sizeIndex]
    val code = """
        PleosToggleButton(
            text = "즐겨찾기",
            checked = $checked,
            onCheckedChange = { checked = it },
            modifier = Modifier.fillMaxWidth(),
            enabled = $enabled,
            size = PleosControlSize.${size.name},
        )
    """.trimIndent()

    DemoWorkbench(
        code = code,
        onReset = {
            sizeIndex = 1
            enabled = true
            checked = false
            lastEvent = "토글 버튼을 눌러보세요."
        },
        preview = {
            PleosToggleButton(
                text = "즐겨찾기",
                checked = checked,
                onCheckedChange = {
                    checked = it
                    lastEvent = "onCheckedChange($it)가 호출되었습니다."
                },
                modifier = Modifier.fillMaxWidth().testTag("preview-toggle"),
                enabled = enabled,
                size = size,
            )
            EventLabel("선택 상태: ${if (checked) "켜짐" else "꺼짐"}", Modifier.testTag("toggle-state"))
            EventLabel(lastEvent)
        },
        controls = {
            ChoiceControl(
                label = "크기",
                options = listOf("Large · 100", "Medium · 80", "Small · 64"),
                selectedIndex = sizeIndex,
                onSelected = { sizeIndex = it },
                tag = "control-size",
            )
            BooleanControl("활성화", enabled, { enabled = it }, "control-enabled")
            BooleanControl(
                label = "선택 상태",
                checked = checked,
                onCheckedChange = {
                    checked = it
                    lastEvent = "컨트롤에서 선택 상태를 변경했습니다."
                },
                tag = "control-checked",
            )
        },
    )
}
