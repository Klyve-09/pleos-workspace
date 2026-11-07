package dev.sample.pleos.design.demo.demos.controllers

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import dev.sample.pleos.design.demo.catalog.ui.BooleanControl
import dev.sample.pleos.design.demo.catalog.ui.ChoiceControl
import dev.sample.pleos.design.demo.catalog.ui.DemoWorkbench
import dev.sample.pleos.design.demo.catalog.ui.EventLabel
import dev.klyves.pleos.designsystem.components.controllers.PleosSlider
import kotlin.math.roundToInt

@Composable
fun SliderDemo() {
    var value by rememberSaveable { mutableStateOf(50f) }
    var enabled by rememberSaveable { mutableStateOf(true) }
    val presets = listOf(25f, 50f, 75f)
    val displayedValue = value.roundToInt()

    DemoWorkbench(
        code = """
            var value by rememberSaveable { mutableStateOf(${value}f) }
            PleosSlider(
                value = value,
                onValueChange = { value = it },
                label = "미디어 음량",
                valueRange = 0f..100f,
                enabled = $enabled,
            )
        """.trimIndent(),
        onReset = { value = 50f; enabled = true },
        preview = {
            PleosSlider(
                value = value,
                onValueChange = { value = it },
                label = "미디어 음량",
                valueRange = 0f..100f,
                enabled = enabled,
                modifier = Modifier.testTag("preview-slider"),
            )
            EventLabel(
                text = "값: $displayedValue / 100",
                modifier = Modifier.testTag("slider-state"),
            )
        },
        controls = {
            BooleanControl("활성화", enabled, { enabled = it }, "control-enabled")
            ChoiceControl(
                label = "값 프리셋",
                options = listOf("25", "50", "75"),
                selectedIndex = presets.indexOf(value),
                onSelected = { value = presets[it] },
                tag = "control-value",
            )
        },
    )
}
