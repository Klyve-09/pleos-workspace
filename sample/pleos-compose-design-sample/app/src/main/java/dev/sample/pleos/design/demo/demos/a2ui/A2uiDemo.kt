package dev.sample.pleos.design.demo.demos.a2ui

import androidx.a2ui.compose.ui.toJsonSchemaString
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import dev.klyves.pleos.a2ui.PleosA2uiContent
import dev.klyves.pleos.a2ui.PleosA2uiImageRenderer
import dev.klyves.pleos.a2ui.PleosA2uiProtocol
import dev.klyves.pleos.a2ui.pleosA2uiCatalog
import dev.klyves.pleos.a2ui.rememberPleosA2uiSession
import dev.klyves.pleos.designsystem.components.actions.PleosButton
import dev.klyves.pleos.designsystem.theme.PleosTextStyles
import dev.sample.pleos.design.demo.R
import dev.sample.pleos.design.demo.catalog.ui.ChoiceControl
import dev.sample.pleos.design.demo.catalog.ui.DemoWorkbench
import dev.sample.pleos.design.demo.catalog.ui.EventLabel
import org.json.JSONObject

internal fun demoA2uiCatalog() = pleosA2uiCatalog(imageRenderer = PleosA2uiImageRenderer { source, description, scale, modifier, onError ->
    if (source == "asset:pleos-lab") {
        Image(painterResource(R.drawable.ic_lab), description, modifier, contentScale = scale)
    } else {
        androidx.compose.runtime.SideEffect { onError(null) }
    }
})

@Composable
fun A2uiDemo() {
    var example by rememberSaveable { mutableIntStateOf(0) }
    var generation by rememberSaveable { mutableIntStateOf(0) }
    var codeMode by rememberSaveable { mutableIntStateOf(0) }
    val catalog = remember { demoA2uiCatalog() }
    val schema = remember(catalog) { JSONObject(catalog.toJsonSchemaString()).toString(2) }
    key(example, generation) {
        val session = rememberPleosA2uiSession(catalog)
        val surfaces by session.surfaces.collectAsState()
        var lastEvent by remember { mutableStateOf("이벤트 없음") }
        var updates by remember { mutableIntStateOf(0) }
        val components = remember(example) { A2uiExamples.components(example) }
        LaunchedEffect(session) { session.setSurface(DemoSurfaceId, components, A2uiExamples.data()) }
        val messages = remember(example) {
            listOf(
                PleosA2uiProtocol.createSurface(DemoSurfaceId, catalog.id),
                PleosA2uiProtocol.updateData(DemoSurfaceId, A2uiExamples.data()),
                PleosA2uiProtocol.updateComponents(DemoSurfaceId, components),
            ).joinToString("\n")
        }
        DemoWorkbench(
            code = if (codeMode == 0) messages else schema,
            onReset = { generation++ },
            preview = {
                Text("A2UI v0.9.1 · AndroidX 1.0.0-alpha02", style = PleosTextStyles.caption)
                if (surfaces.isEmpty()) Text("Surface가 없습니다.", Modifier.testTag("a2ui-empty"), style = PleosTextStyles.body)
                PleosA2uiContent(session, Modifier.fillMaxWidth().testTag("a2ui-preview")) { event ->
                    lastEvent = event.type + " · " + event.context.entries.joinToString { (key, value) -> "$key=$value" }
                }
                EventLabel(lastEvent, Modifier.testTag("a2ui-event"))
            },
            controls = {
                ChoiceControl("예제", listOf("카드", "입력", "탭·목록"), example, { example = it }, "a2ui-example")
                Text("지원: " + catalog.components.joinToString { it.name }, style = PleosTextStyles.caption)
                PleosButton("데이터 갱신", {
                    updates++
                    session.submit(PleosA2uiProtocol.updateData(DemoSurfaceId, "데이터 갱신 $updates", "/title"))
                }, Modifier.testTag("a2ui-update"))
                PleosButton("Surface 삭제", { session.deleteSurface(DemoSurfaceId) }, Modifier.testTag("a2ui-delete"))
                PleosButton("다시 만들기", { session.setSurface(DemoSurfaceId, components, A2uiExamples.data()) }, Modifier.testTag("a2ui-create"))
                PleosButton("버전 오류 확인", {
                    session.submit("{\"version\":\"v1.0\",\"deleteSurface\":{\"surfaceId\":\"$DemoSurfaceId\"}}")
                }, Modifier.testTag("a2ui-invalid"))
                ChoiceControl("사용 예", listOf("초기 JSONL", "카탈로그 스키마"), codeMode, { codeMode = it }, "a2ui-code")
            },
        )
    }
}
