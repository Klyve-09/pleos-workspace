package dev.pleosws.gleosample.gleo

import android.content.Context
import android.content.Intent
import android.util.Log
import dev.pleosws.gleosample.radio.CallbackStatus
import dev.pleosws.gleosample.radio.RadioActions
import dev.pleosws.gleosample.radio.RadioEngine
import dev.pleosws.gleosample.radio.RadioResult
import dev.pleosws.gleosample.radio.RadioStore
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener

object GleoContract {
    const val ACTION_PARAM = "ACTION_PARAM"
    const val RESPONSE_ACTION = "ai.pleos.playground.intent.action.APP_ACTION_RESPONSE"
    const val GLEO_PACKAGE = "ai.umos.ambientai"

    @Suppress("DEPRECATION")
    fun readParameters(intent: Intent, functionName: String): Map<String, Any?> {
        val allowed = RadioActions.parameters[functionName].orEmpty()
        val bundle = intent.extras
        val payload: JSONObject = if (bundle?.containsKey(ACTION_PARAM) == true) {
            when (val raw = bundle.get(ACTION_PARAM)) {
                null -> JSONObject()
                is String -> {
                    require(raw.length <= 4096) { "The parameter payload is too large." }
                    val first = parseValue(raw.ifBlank { "{}" })
                    val decoded = if (first is String) parseValue(first) else first
                    when (decoded) {
                        is JSONObject -> decoded
                        JSONObject.NULL -> JSONObject()
                        else -> error("Action parameters must be a JSON object.")
                    }
                }
                else -> error("ACTION_PARAM must contain a JSON string.")
            }
        } else {
            JSONObject().also { json ->
                allowed.forEach { key -> if (bundle?.containsKey(key) == true) json.put(key, bundle.get(key)) }
            }
        }
        return allowed.filter { payload.has(it) }.associateWith { key ->
            payload.opt(key).takeUnless { it === JSONObject.NULL }
        }
    }

    private fun parseValue(text: String): Any {
        val parser = JSONTokener(text)
        val value = parser.nextValue()
        require(parser.nextClean() == '\u0000') { "Unexpected data after the parameter object." }
        return value
    }

    fun callback(functionName: String, result: RadioResult, store: RadioStore): JSONObject =
        JSONObject().put("functionName", functionName)
            .put("status", result.status.wireValue)
            .put("message", result.message)
            .put("mode", store.mode().wireValue)
            .put("data", JSONArray(result.data.map { JSONObject(it) }).toString())

    private fun diagnosticParameters(parameters: Map<String, Any?>): JSONObject = JSONObject().also { json ->
        parameters.forEach { (key, value) ->
            json.put(key, if (value is Number && !value.toDouble().isFinite()) value.toString() else value)
        }
    }

    fun requestParametersForLog(parameters: Map<String, Any?>): JSONObject = diagnosticParameters(parameters)
}

enum class RequestOrigin(val label: String) {
    LOCAL("화면 테스트"), EXTERNAL("외부 Action")
}

object GleoActions {
    fun handle(context: Context, intent: Intent, origin: RequestOrigin = RequestOrigin.EXTERNAL): RadioResult {
        val started = android.os.SystemClock.elapsedRealtime()
        val store = RadioStore(context)
        val rawAction = intent.action.orEmpty()
        val function = RadioActions.normalize(rawAction, context.packageName)
        var parameters: Map<String, Any?> = emptyMap()
        val result = try {
            if (function == null) {
                RadioEngine().execute(rawAction, parameters, store.state())
            } else {
                parameters = GleoContract.readParameters(intent, function)
                RadioEngine().execute(function, parameters, store.state())
            }
        } catch (_: Exception) {
            RadioResult(CallbackStatus.FAIL, "The action parameters could not be read as a JSON object.",
                "Action 파라미터 형식을 확인해 주세요.", store.state())
        }
        store.saveState(result.state)
        val response = GleoContract.callback(function ?: rawAction.take(100), result, store)
        var callbackDispatched = false
        var dispatchError: String? = null
        if (origin == RequestOrigin.EXTERNAL && function != null) {
            try {
                context.sendBroadcast(Intent(GleoContract.RESPONSE_ACTION)
                    .putExtra("packageName", context.packageName)
                    .putExtra("response", response.toString()))
                callbackDispatched = true
            } catch (failure: RuntimeException) {
                dispatchError = failure.javaClass.simpleName
            }
        }
        val event = JSONObject().put("origin", origin.name)
            .put("rawAction", rawAction.take(200)).put("functionName", function ?: rawAction.take(100))
            .put("parameters", GleoContract.requestParametersForLog(parameters))
            .put("status", result.status.wireValue).put("summary", result.summary)
            .put("callback", response).put("callbackDispatched", callbackDispatched)
            .put("callbackDispatchError", dispatchError ?: JSONObject.NULL)
            .put("elapsedMs", android.os.SystemClock.elapsedRealtime() - started)
        store.record(event)
        Log.i("GleoSample", "ActionHandled " + event.toString())
        return result
    }

    fun local(context: Context, action: String, parameters: Map<String, Any?>): RadioResult =
        handle(context, Intent(action).putExtra(GleoContract.ACTION_PARAM, JSONObject(parameters).toString()),
            RequestOrigin.LOCAL)

    fun stopLocal(context: Context) {
        val store = RadioStore(context)
        store.saveState(store.state().copy(playing = false))
        store.record(JSONObject().put("origin", RequestOrigin.LOCAL.name)
            .put("functionName", "LOCAL_STOP").put("status", "success")
            .put("summary", "데모 재생을 중지했습니다.").put("callbackDispatched", false))
    }
}
