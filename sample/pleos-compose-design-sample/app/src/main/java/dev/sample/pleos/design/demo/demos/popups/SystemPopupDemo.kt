package dev.sample.pleos.design.demo.demos.popups

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import dev.klyves.pleos.designsystem.components.actions.PleosButton
import dev.klyves.pleos.designsystem.components.popups.PleosPopup
import dev.klyves.pleos.designsystem.components.popups.PleosPopupButtonAlignment
import dev.klyves.pleos.designsystem.components.popups.PleosPopupSize
import dev.klyves.pleos.designsystem.theme.PleosSpacing
import dev.klyves.pleos.designsystem.theme.PleosTextStyles
import dev.sample.pleos.design.demo.catalog.ui.BooleanControl
import dev.sample.pleos.design.demo.catalog.ui.ChoiceControl
import dev.sample.pleos.design.demo.catalog.ui.DemoWorkbench
import dev.sample.pleos.design.demo.catalog.ui.EventLabel

@Composable
fun SystemPopupDemo() {
    var open by rememberSaveable { mutableStateOf(false) }
    var large by rememberSaveable { mutableStateOf(false) }
    var twoActions by rememberSaveable { mutableStateOf(true) }
    var longBody by rememberSaveable { mutableStateOf(false) }
    var alignment by rememberSaveable { mutableIntStateOf(0) }
    var result by rememberSaveable { mutableStateOf("아직 선택하지 않았습니다") }
    DemoWorkbench(
        code = """
            PleosPopup(
                title = "앱 소개",
                onDismissRequest = { open = false },
                confirmText = "닫기",
                onConfirm = { open = false },
                size = PleosPopupSize.Medium,
            ) { Text("서비스에 맞는 내용을 표시합니다.") }
        """.trimIndent(),
        onReset = {
            open = false
            large = false
            twoActions = true
            longBody = false
            alignment = 0
            result = "초기화했습니다"
        },
        preview = {
            PleosButton("팝업 열기", { open = true }, Modifier.testTag("open-popup"))
            EventLabel(result, Modifier.testTag("popup-result"))
        },
        controls = {
            BooleanControl("Large · 1200 / Medium · 760", large, { large = it }, "popup-large")
            BooleanControl("보조 버튼", twoActions, { twoActions = it }, "popup-two-actions")
            BooleanControl("긴 본문", longBody, { longBody = it }, "popup-long-body")
            ChoiceControl(
                "버튼 배치", listOf("자동", "가로", "세로"), alignment,
                { alignment = it }, "popup-alignment",
            )
        },
    )
    if (open) {
        PleosPopup(
            title = "System Popup",
            onDismissRequest = {
                open = false
                result = "뒤로 가기로 닫았습니다"
            },
            confirmText = "확인",
            onConfirm = {
                open = false
                result = "확인했습니다"
            },
            secondaryText = if (twoActions) "취소" else null,
            onSecondary = {
                open = false
                result = "취소했습니다"
            },
            size = if (large) PleosPopupSize.Large else PleosPopupSize.Medium,
            buttonAlignment = PleosPopupButtonAlignment.entries[alignment],
            modifier = Modifier.testTag("preview-system-popup"),
            description = "제목·스크롤 본문·하단 동작을 공통으로 구성합니다.",
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(PleosSpacing.paragraph)) {
                repeat(if (longBody) 20 else 1) {
                    Text("서비스의 내용을 이 영역에 표시합니다. 긴 본문을 읽는 동안에도 하단 버튼을 사용할 수 있습니다.", style = PleosTextStyles.body)
                }
            }
        }
    }
}
