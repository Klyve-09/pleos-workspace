package dev.sample.pleos.design.demo.demos.fields

import androidx.compose.foundation.layout.fillMaxWidth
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
import dev.klyves.pleos.designsystem.components.fields.PleosTextField

@Composable
fun TextFieldDemo() {
    var value by rememberSaveable { mutableStateOf("") }
    var enabled by rememberSaveable { mutableStateOf(true) }
    var isError by rememberSaveable { mutableStateOf(false) }
    var showSupporting by rememberSaveable { mutableStateOf(true) }
    val supportingText = if (showSupporting) {
        if (isError) "입력 값을 확인해 주세요." else "아래 입력란에 텍스트를 입력해 보세요."
    } else null
    val escapedValue = value
        .replace("\\", "\\\\")
        .replace("\"", "\\\"")
        .replace("\n", "\\n")
        .replace("\r", "\\r")
        .replace("\t", "\\t")
        .replace("\$", "\\\$")
    val supportingCode = supportingText?.let { "\"$it\"" } ?: "null"

    DemoWorkbench(
        code = """
            var value by rememberSaveable { mutableStateOf("$escapedValue") }
            PleosTextField(
                value = value,
                onValueChange = { value = it },
                label = "테스트 입력",
                enabled = $enabled,
                isError = $isError,
                supportingText = $supportingCode,
            )
        """.trimIndent(),
        onReset = {
            value = ""
            enabled = true
            isError = false
            showSupporting = true
        },
        preview = {
            PleosTextField(
                value = value,
                onValueChange = { value = it },
                label = "테스트 입력",
                enabled = enabled,
                isError = isError,
                supportingText = supportingText,
                modifier = Modifier.fillMaxWidth().testTag("preview-text-field"),
            )
            EventLabel(
                text = "입력: ${value.ifEmpty { "(비어 있음)" }} · ${value.length}자",
                modifier = Modifier.testTag("text-state"),
            )
        },
        controls = {
            BooleanControl("활성화", enabled, { enabled = it }, "control-enabled")
            BooleanControl("오류 표시", isError, { isError = it }, "control-error")
            BooleanControl("보조 문구", showSupporting, { showSupporting = it }, "control-supporting")
        },
    )
}
