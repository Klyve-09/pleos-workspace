package dev.sample.pleos.design.demo.demos.layout

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import dev.sample.pleos.design.demo.catalog.ui.ChoiceControl
import dev.sample.pleos.design.demo.catalog.ui.DemoWorkbench
import dev.klyves.pleos.designsystem.components.layout.PleosPanel

@Composable
fun PanelDemo() {
    var titleVariant by rememberSaveable { mutableStateOf(0) }
    var contentVariant by rememberSaveable { mutableStateOf(0) }
    val titles = listOf("주행 정보", "다음 여정을 위한 주행 정보와 안내")
    val contents = listOf(
        "현재 경로의 안내 정보를 표시합니다.",
        "현재 경로의 안내 정보를 표시합니다.\n\n긴 본문에서도 패널의 내부 간격과 내용 배치를 확인할 수 있습니다.",
    )
    val title = titles[titleVariant]
    val content = contents[contentVariant]
    val contentCode = content.replace("\n", "\\n")

    DemoWorkbench(
        code = """
            PleosPanel(modifier = Modifier.fillMaxWidth()) {
                Text("$title", style = MaterialTheme.typography.titleSmall)
                Text("$contentCode", style = MaterialTheme.typography.bodySmall)
            }
        """.trimIndent(),
        onReset = { titleVariant = 0; contentVariant = 0 },
        preview = {
            PleosPanel(modifier = Modifier.fillMaxWidth().testTag("preview-panel")) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(content, style = MaterialTheme.typography.bodySmall)
            }
        },
        controls = {
            ChoiceControl(
                label = "제목",
                options = listOf("짧은 제목", "긴 제목"),
                selectedIndex = titleVariant,
                onSelected = { titleVariant = it },
                tag = "control-title",
            )
            ChoiceControl(
                label = "본문",
                options = listOf("한 문단", "여러 문단"),
                selectedIndex = contentVariant,
                onSelected = { contentVariant = it },
                tag = "control-content",
            )
        },
    )
}
