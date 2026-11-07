package dev.pleosws.gleosample.gleo

import android.content.Context
import android.content.Intent
import android.util.Log
import dev.klyves.pleos.gleo.GleoTransport
import dev.pleosws.gleosample.radio.CallbackStatus
import dev.pleosws.gleosample.radio.RadioActions
import dev.pleosws.gleosample.radio.RadioEngine
import dev.pleosws.gleosample.radio.RadioResult
import dev.pleosws.gleosample.radio.RadioStore
import org.json.JSONObject

object GleoContract {
    const val ACTION_PARAM = GleoTransport.ACTION_PARAM
    const val RESPONSE_ACTION = GleoTransport.RESPONSE_ACTION
    const val GLEO_PACKAGE = GleoTransport.GLEO_PACKAGE

    fun readParameters(intent: Intent, functionName: String): Map<String, Any?> =
        GleoTransport.readParameters(intent, RadioActions.parameters[functionName].orEmpty())

    fun callback(functionName: String, result: RadioResult, store: RadioStore): JSONObject =
        GleoTransport.createCallback(
            functionName, result.status.wireValue, result.message, store.mode().wireValue, result.data,
        )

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
        val function = GleoTransport.normalizeAction(rawAction, context.packageName, RadioActions.parameters.keys)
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
                GleoTransport.sendCallback(context, response)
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
