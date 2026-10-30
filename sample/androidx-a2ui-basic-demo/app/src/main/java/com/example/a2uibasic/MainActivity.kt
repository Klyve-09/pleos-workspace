package com.example.a2uibasic

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.a2ui.compose.runtime.A2uiMessageParser
import androidx.a2ui.compose.ui.A2uiMessageProcessor
import androidx.a2ui.compose.ui.catalog.A2uiBasicCatalogV1
import androidx.a2ui.model.catalog.functions.A2uiLocaleProvider
import androidx.a2ui.model.processor.processInput
import androidx.a2ui.model.protocol.A2uiClientEventMessage
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.a2ui.A2uiSurface
import androidx.compose.material3.a2ui.catalog.MaterialA2uiBasicCatalogV1Defaults
import androidx.compose.material3.a2ui.catalog.materialA2uiBasicCatalogV1
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme { DemoScreen() } }
    }
}

class DemoViewModel : ViewModel() {
    private val parser = A2uiMessageParser()
    private val catalog = materialA2uiBasicCatalogV1(
        image = MaterialA2uiBasicCatalogV1Defaults.image { _, _, _, _, _ -> },
        video = MaterialA2uiBasicCatalogV1Defaults.video { _, _, _ -> },
        audioPlayer = MaterialA2uiBasicCatalogV1Defaults.audioPlayer { _, _, _, _ -> },
        urlOpener = {},
        messageFormatter = { pattern, _, _ -> pattern },
        localeProvider = A2uiLocaleProvider.Default,
    )
    private val processor = A2uiMessageProcessor(catalogs = listOf(catalog))
    val surfaces = processor.activeSurfaces
    private var count = 0

    init {
        viewModelScope.launch(Dispatchers.Default) { processor.collectMessages() }
        viewModelScope.launch {
            processor.outboundEvents.collect { event ->
                if (event is A2uiClientEventMessage && event.type == "increment") {
                    count++
                    send(message("updateDataModel", "path" to "/status", "value" to statusText()))
                }
            }
        }
        send(message("createSurface", "catalogId" to A2uiBasicCatalogV1.CatalogId))
        send(message("updateDataModel", "value" to JSONObject().put("status", statusText())))
        send(message("updateComponents", "components" to components()))
    }

    private fun statusText() = "버튼을 누른 횟수: $count"
    private fun send(json: String) = processor.processInput(parser, json)

    private fun message(kind: String, vararg entries: Pair<String, Any>): String {
        val payload = JSONObject().put("surfaceId", "main")
        entries.forEach { (key, value) -> payload.put(key, value) }
        return JSONObject().put("version", "v0.9.1").put(kind, payload).toString()
    }

    private fun component(id: String, type: String, vararg properties: Pair<String, Any>): JSONObject =
        JSONObject().put("id", id).put("component", type).apply {
            properties.forEach { (key, value) -> put(key, value) }
        }

    private fun components(): JSONArray = JSONArray(listOf(
        component("root", "Column", "children" to JSONArray(listOf("title", "description", "status", "button"))),
        component("title", "Text", "text" to "AndroidX A2UI 데모", "variant" to "h2"),
        component("description", "Text", "text" to "JSON 메시지를 네이티브 Compose 화면으로 표시합니다."),
        component("status", "Text", "text" to JSONObject().put("path", "/status")),
        component("button_label", "Text", "text" to "횟수 늘리기"),
        component("button", "Button", "child" to "button_label", "variant" to "primary",
            "action" to JSONObject().put("event", JSONObject().put("name", "increment").put("context", JSONObject()))),
    ))
}

@Composable
private fun DemoScreen(model: DemoViewModel = viewModel()) {
    val surfaces by model.surfaces.collectAsStateWithLifecycle()
    Scaffold { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(24.dp)) {
            surfaces.forEach { surface -> key(surface.id) { A2uiSurface(surfaceModel = surface) } }
        }
    }
}
