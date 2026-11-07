package dev.sample.pleos.design.demo.demos.tabs

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import dev.sample.pleos.design.demo.catalog.ui.ChoiceControl
import dev.sample.pleos.design.demo.catalog.ui.DemoWorkbench
import dev.sample.pleos.design.demo.catalog.ui.EventLabel
import dev.klyves.pleos.designsystem.components.tabs.PleosTabs

@Composable
fun TabsDemo() {
    var selectedIndex by rememberSaveable { mutableStateOf(0) }
    var itemCount by rememberSaveable { mutableStateOf(3) }
    val items = listOf("내비", "미디어", "설정").take(itemCount)
    val itemsCode = items.joinToString { "\"$it\"" }

    DemoWorkbench(
        code = """
            val items = listOf($itemsCode)
            var selectedIndex by rememberSaveable { mutableStateOf($selectedIndex) }
            PleosTabs(
                items = items,
                selectedIndex = selectedIndex,
                onSelected = { selectedIndex = it },
            )
        """.trimIndent(),
        onReset = { selectedIndex = 0; itemCount = 3 },
        preview = {
            PleosTabs(
                items = items,
                selectedIndex = selectedIndex,
                onSelected = { selectedIndex = it },
                modifier = Modifier.testTag("preview-tabs"),
            )
            EventLabel(
                text = "선택: ${items[selectedIndex]} (${selectedIndex + 1} / $itemCount)",
                modifier = Modifier.testTag("tab-state"),
            )
        },
        controls = {
            ChoiceControl(
                label = "탭 개수",
                options = listOf("2개", "3개"),
                selectedIndex = itemCount - 2,
                onSelected = {
                    itemCount = it + 2
                    selectedIndex = selectedIndex.coerceAtMost(itemCount - 1)
                },
                tag = "control-count",
            )
            ChoiceControl(
                label = "선택 탭",
                options = items,
                selectedIndex = selectedIndex,
                onSelected = { selectedIndex = it },
                tag = "control-selected",
            )
        },
    )
}
