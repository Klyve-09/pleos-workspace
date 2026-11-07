package dev.sample.pleos.design.demo.demos.actions

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import dev.klyves.pleos.designsystem.components.actions.PleosControlSize
import dev.klyves.pleos.designsystem.components.actions.PleosIconButton
import dev.sample.pleos.design.demo.R
import dev.sample.pleos.design.demo.catalog.ui.BooleanControl
import dev.sample.pleos.design.demo.catalog.ui.ChoiceControl
import dev.sample.pleos.design.demo.catalog.ui.DemoWorkbench
import dev.sample.pleos.design.demo.catalog.ui.EventLabel

@Composable
fun IconButtonDemo() {
    var sizeIndex by rememberSaveable { mutableIntStateOf(1) }
    var selected by rememberSaveable { mutableStateOf(false) }
    var clickCount by rememberSaveable { mutableIntStateOf(0) }
    val size = PleosControlSize.entries[sizeIndex]
    val code = """
        var selected by rememberSaveable { mutableStateOf(false) }
        PleosIconButton(
            contentDescription = "항목 선택",
            onClick = { selected = !selected },
            size = PleosControlSize.${size.name},
            selected = selected,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_catalog_add),
                contentDescription = null,
                modifier = Modifier.size(48.dp),
            )
        }
    """.trimIndent()

    DemoWorkbench(
        code = code,
        onReset = {
            sizeIndex = 1
            selected = false
            clickCount = 0
        },
        preview = {
            PleosIconButton(
                contentDescription = "항목 선택",
                onClick = {
                    selected = !selected
                    clickCount++
                },
                modifier = Modifier.testTag("preview-icon-button"),
                size = size,
                selected = selected,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_catalog_add),
                    contentDescription = null,
                    modifier = Modifier.size(48.dp),
                )
            }
            EventLabel("클릭 ${clickCount}회", Modifier.testTag("icon-button-count"))
            EventLabel("선택 상태: ${if (selected) "켜짐" else "꺼짐"}")
        },
        controls = {
            ChoiceControl(
                label = "크기",
                options = listOf("Large · 100", "Medium · 80", "Small · 64"),
                selectedIndex = sizeIndex,
                onSelected = { sizeIndex = it },
                tag = "control-size",
            )
            BooleanControl("선택 상태", selected, { selected = it }, "control-selected")
        },
    )
}
