package dev.sample.pleos.design.demo.demos.a2ui

import dev.klyves.pleos.a2ui.PleosA2uiProtocol.component
import dev.klyves.pleos.a2ui.PleosA2uiProtocol.event
import dev.klyves.pleos.a2ui.PleosA2uiProtocol.path
import org.json.JSONArray
import org.json.JSONObject

internal const val DemoSurfaceId = "pleos-catalog-demo"

/** Offline fixtures use exactly the schema exported by pleos/a2ui. */
internal object A2uiExamples {
    fun data(): JSONObject = JSONObject()
        .put("title", "Pleos A2UI 미리보기")
        .put("note", "").put("checked", false).put("level", 50)
        .put("items", JSONArray().put(JSONObject().put("name", "첫 번째 항목")).put(JSONObject().put("name", "두 번째 항목")))

    fun components(example: Int): JSONArray = when (example) {
        1 -> input()
        2 -> tabs()
        else -> card()
    }

    private fun card() = JSONArray(listOf(
        component("root", "Card", "child" to "body"),
        component("body", "Column", "children" to JSONArray(listOf("title", "image", "divider", "row"))),
        component("title", "Text", "text" to path("/title"), "variant" to "h4"),
        component("image", "Image", "url" to "asset:pleos-lab", "description" to "카탈로그 아이콘", "variant" to "smallFeature"),
        component("divider", "Divider"),
        component("row", "Row", "children" to JSONArray(listOf("icon", "description")), "align" to "center"),
        component("icon", "Icon", "name" to "check"),
        component("description", "Text", "text" to "공통 테마·컴포넌트로 렌더링합니다.", "weight" to 1),
    ))

    private fun input() = JSONArray(listOf(
        component("root", "Column", "children" to JSONArray(listOf("title", "note", "checked", "level", "send"))),
        component("title", "Text", "text" to path("/title"), "variant" to "h4"),
        component("note", "TextField", "label" to "메모", "value" to path("/note")),
        component("checked", "CheckBox", "label" to "선택 확인", "value" to path("/checked")),
        component("level", "Slider", "label" to "강도", "min" to 0, "max" to 100, "value" to path("/level")),
        component("send-label", "Text", "text" to "보내기"),
        component("send", "Button", "child" to "send-label", "variant" to "primary",
            "checks" to JSONArray().put(JSONObject()
                .put("condition", JSONObject().put("call", "required").put("args", JSONObject().put("value", path("/note"))))
                .put("message", "메모를 입력해 주세요.")),
            "action" to event("submitForm", JSONObject()
                .put("note", path("/note")).put("checked", path("/checked")).put("level", path("/level")))),
    ))

    private fun tabs() = JSONArray(listOf(
        component("root", "Column", "children" to JSONArray(listOf("title", "tabs"))),
        component("title", "Text", "text" to path("/title"), "variant" to "h4"),
        component("tabs", "Tabs", "tabs" to JSONArray()
            .put(JSONObject().put("title", "목록").put("child", "items"))
            .put(JSONObject().put("title", "설명").put("child", "about"))),
        component("items", "List", "children" to JSONObject().put("path", "/items").put("componentId", "item")),
        component("item", "Text", "text" to path("name")),
        component("about", "Text", "text" to "탭 선택은 클라이언트가 관리합니다."),
    ))
}
