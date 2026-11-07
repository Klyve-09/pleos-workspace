package dev.klyves.pleos.a2ui

import org.json.JSONArray
import org.json.JSONObject

/** Wire helpers only. The host assembles its own components, data and actions. */
object PleosA2uiProtocol {
    const val Version = "v0.9.1"

    fun createSurface(surfaceId: String, catalogId: String): String =
        message("createSurface", surfaceId, "catalogId" to catalogId)

    fun updateComponents(surfaceId: String, components: JSONArray): String =
        message("updateComponents", surfaceId, "components" to components)

    fun updateData(surfaceId: String, value: Any?, path: String = "/"): String =
        message("updateDataModel", surfaceId, "path" to path, "value" to (value ?: JSONObject.NULL))

    fun deleteSurface(surfaceId: String): String = message("deleteSurface", surfaceId)

    fun component(id: String, type: String, vararg properties: Pair<String, Any>): JSONObject =
        JSONObject().put("id", id).put("component", type).apply {
            properties.forEach { (key, value) -> put(key, value) }
        }

    fun path(value: String): JSONObject = JSONObject().put("path", value)

    fun event(name: String, context: JSONObject = JSONObject()): JSONObject =
        JSONObject().put("event", JSONObject().put("name", name).put("context", context))

    private fun message(kind: String, surfaceId: String, vararg properties: Pair<String, Any>): String {
        require(surfaceId.isNotBlank())
        val body = JSONObject().put("surfaceId", surfaceId)
        properties.forEach { (key, value) -> body.put(key, value) }
        return JSONObject().put("version", Version).put(kind, body).toString()
    }
}
