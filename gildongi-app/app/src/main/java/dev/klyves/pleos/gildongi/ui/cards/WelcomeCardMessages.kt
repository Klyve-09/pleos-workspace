package dev.klyves.pleos.gildongi.ui.cards

import androidx.a2ui.compose.ui.catalog.A2uiBasicCatalogV1
import org.json.JSONArray
import org.json.JSONObject

/** The app assembles card messages locally; an AI model never generates this UI (ADR 0001). */
internal object WelcomeCardMessages {
    private const val SURFACE_ID = "journey"

    fun createSurface(): String =
        message("createSurface", JSONObject().put("catalogId", A2uiBasicCatalogV1.CatalogId))

    fun updateText(title: String, body: String): String = message(
        "updateComponents",
        JSONObject().put(
            "components",
            JSONArray().apply {
                put(
                    JSONObject().put("id", "root").put("component", "Column")
                        .put("children", JSONArray(listOf("title", "body"))),
                )
                put(
                    JSONObject().put("id", "title").put("component", "Text")
                        .put("text", title).put("variant", "h3"),
                )
                put(
                    JSONObject().put("id", "body").put("component", "Text")
                        .put("text", body),
                )
            },
        ),
    )

    private fun message(kind: String, body: JSONObject): String = JSONObject()
        .put("version", "v0.9.1")
        .put(kind, body.put("surfaceId", SURFACE_ID))
        .toString()
}
