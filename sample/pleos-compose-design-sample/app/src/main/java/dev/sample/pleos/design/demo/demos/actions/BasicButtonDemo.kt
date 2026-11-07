package dev.sample.pleos.design.demo.demos.actions

import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import dev.sample.pleos.design.demo.R
import dev.sample.pleos.design.demo.catalog.ui.BooleanControl
import dev.sample.pleos.design.demo.catalog.ui.ChoiceControl
import dev.sample.pleos.design.demo.catalog.ui.DemoWorkbench
import dev.sample.pleos.design.demo.catalog.ui.EventLabel
import dev.klyves.pleos.designsystem.components.actions.PleosButton
import dev.klyves.pleos.designsystem.components.actions.PleosButtonStyle
import dev.klyves.pleos.designsystem.components.actions.PleosControlSize

@Composable
fun BasicButtonDemo() {
    var sizeIndex by rememberSaveable { mutableIntStateOf(1) }
    var styleIndex by rememberSaveable { mutableIntStateOf(0) }
    var enabled by rememberSaveable { mutableStateOf(true) }
    var loading by rememberSaveable { mutableStateOf(false) }
    var leading by rememberSaveable { mutableStateOf(false) }
    var trailing by rememberSaveable { mutableStateOf(false) }
    var clickCount by rememberSaveable { mutableIntStateOf(0) }
    var lastEvent by rememberSaveable { mutableStateOf("버튼을 눌러보세요.") }
    val size = PleosControlSize.entries[sizeIndex]
    val style = PleosButtonStyle.entries[styleIndex]
    val iconSize = if (size == PleosControlSize.Small) 32.dp else 48.dp
    val code = """
        var clickCount by rememberSaveable { mutableIntStateOf(0) }
        PleosButton(
            text = "클릭 테스트",
            onClick = { clickCount++ },
            modifier = Modifier.fillMaxWidth(),
            size = PleosControlSize.${size.name},
            style = PleosButtonStyle.${style.name},
            enabled = $enabled,
            loading = $loading,
            leadingIcon = ${if (leading) "{ Icon(painterResource(R.drawable.ic_catalog_add), null, Modifier.size(${iconSize.value.toInt()}.dp)) }" else "null"},
            trailingIcon = ${if (trailing) "{ Icon(painterResource(R.drawable.ic_catalog_forward), null, Modifier.size(${iconSize.value.toInt()}.dp)) }" else "null"},
        )
    """.trimIndent()

    DemoWorkbench(
        code = code,
        onReset = {
            sizeIndex = 1
            styleIndex = 0
            enabled = true
            loading = false
            leading = false
            trailing = false
            clickCount = 0
            lastEvent = "버튼을 눌러보세요."
        },
        preview = {
            PleosButton(
                text = "클릭 테스트",
                onClick = {
                    clickCount++
                    lastEvent = "onClick이 호출되었습니다."
                },
                modifier = Modifier.fillMaxWidth().testTag("preview-button"),
                style = style,
                size = size,
                enabled = enabled,
                loading = loading,
                leadingIcon = if (leading) {
                    { Icon(painterResource(R.drawable.ic_catalog_add), null, Modifier.size(iconSize).clearAndSetSemantics {}) }
                } else null,
                trailingIcon = if (trailing) {
                    { Icon(painterResource(R.drawable.ic_catalog_forward), null, Modifier.size(iconSize).clearAndSetSemantics {}) }
                } else null,
            )
            EventLabel("클릭 ${clickCount}회", Modifier.testTag("button-count"))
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
            ChoiceControl(
                label = "스타일",
                options = listOf("Basic", "Filled"),
                selectedIndex = styleIndex,
                onSelected = { styleIndex = it },
                tag = "control-style",
            )
            BooleanControl("활성화", enabled, { enabled = it }, "control-enabled")
            BooleanControl("로딩 상태", loading, { loading = it }, "control-loading")
            BooleanControl("앞 아이콘", leading, { leading = it }, "control-leading")
            BooleanControl("뒤 아이콘", trailing, { trailing = it }, "control-trailing")
        },
    )
}
