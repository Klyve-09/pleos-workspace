package com.example.a2uisample.agent

import android.content.res.Resources
import android.util.Log
import androidx.a2ui.model.protocol.A2uiClientEventMessage
import com.example.a2uisample.R
import com.example.a2uisample.TAG
import java.io.IOException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import org.json.JSONException
import org.json.JSONObject

/** Jev classifies the problem; localized application code turns that decision into A2UI. */
internal class JevAgent(
    private val resources: Resources,
    private val provider: JevDecisionProvider,
    private val minConfidence: Double = 0.6,
) : Agent {
    private val ui = JevCoffeeUi(resources)
    private var session = Session()

    init {
        require(minConfidence.isFinite() && minConfidence in 0.0..1.0)
    }

    override fun connect(): Flow<String> = flow {
        emit(createSurface())
        ui.start().forEach { emit(it) }
    }

    override fun respondTo(event: A2uiClientEventMessage): Flow<String> = flow {
        if (event.type == "startOver") {
            session = Session()
            ui.start().forEach { emit(it) }
            return@flow
        }
        val selectedMethod = event.selection("method").singleOrNull()?.let { id ->
            BrewMethod.entries.singleOrNull { it.id == id && it != BrewMethod.UNKNOWN }
        }
        val selectedTastes = event.selection("taste").mapNotNull { id ->
            BrewTaste.entries.singleOrNull { it.id == id && it != BrewTaste.UNKNOWN }
        }
        val inputError = when (event.type) {
            "describeProblem" -> R.string.jev_enter_problem.takeIf { (event.context["problem"] as? String).isNullOrBlank() }
            "answerQuestions" -> R.string.jev_select_answers.takeIf { selectedMethod == null || selectedTastes.isEmpty() }
            "reportResult" -> R.string.jev_select_result.takeIf { selectedTastes.isEmpty() }
            else -> R.string.jev_invalid_action
        }
        if (inputError != null) {
            emit(setData("/prompt", resources.getString(inputError)))
            return@flow
        }
        emit(setData("/prompt", resources.getString(R.string.status_thinking)))
        val base = if (event.type == "describeProblem") Session(problem = event.context["problem"] as String) else session
        val currentEvent = JSONObject().put("name", event.type).put("context", JSONObject(event.context))
        val knownMethod = selectedMethod ?: base.method
        val state = JSONObject()
            .put("problem", base.problem)
            .put("confirmed_method", knownMethod.id)
            .put("current_event", currentEvent)
            .put("recent_turns", org.json.JSONArray(base.history))
        val messages = try {
            val decision = provider.decide(state)
            currentCoroutineContext().ensureActive()
            // Explicit UI selections are authoritative; classification fills free-text gaps.
            val method = knownMethod.takeUnless { it == BrewMethod.UNKNOWN }
                ?: decision.method.value.takeIf { decision.method.confidence >= minConfidence }
                ?: BrewMethod.UNKNOWN
            val taste = selectedTastes.singleOrNull()
                ?: decision.taste.value.takeIf { decision.taste.confidence >= minConfidence }
                ?: BrewTaste.UNKNOWN
            val selectedCoffee = event.type != "describeProblem"
            val nextMessages = when {
                !selectedCoffee && decision.topic.value == CoffeeTopic.OTHER && decision.topic.confidence >= minConfidence ->
                    ui.start(R.string.jev_off_topic, base.problem)
                (!selectedCoffee && (decision.topic.value != CoffeeTopic.COFFEE || decision.topic.confidence < minConfidence)) ||
                    method == BrewMethod.UNKNOWN || taste == BrewTaste.UNKNOWN ->
                    ui.clarify(method, taste)
                else -> ui.diagnose(method, taste, (event.context["shotTime"] as? Number)?.toInt() ?: 28)
            }
            session = Session(base.problem, method, (base.history + currentEvent).takeLast(MAX_HISTORY))
            nextMessages
        } catch (e: JevApiException) {
            Log.w(TAG, "Jev API error " + e.statusCode)
            listOf(setData("/prompt", resources.getString(R.string.error_jev_api, e.statusCode)))
        } catch (e: IOException) {
            Log.w(TAG, "Couldn't reach Jev")
            listOf(setData("/prompt", resources.getString(R.string.error_jev_connection)))
        } catch (e: JSONException) {
            invalidResponse()
        } catch (e: IllegalArgumentException) {
            invalidResponse()
        }
        messages.forEach { emit(it) }
    }

    private fun invalidResponse(): List<String> {
        Log.w(TAG, "Jev returned an invalid decision")
        return listOf(setData("/prompt", resources.getString(R.string.error_jev_response)))
    }

    private fun A2uiClientEventMessage.selection(name: String): List<String> =
        (context[name] as? List<*>).orEmpty().filterIsInstance<String>().distinct()

    private data class Session(
        val problem: String = "",
        val method: BrewMethod = BrewMethod.UNKNOWN,
        val history: List<JSONObject> = emptyList(),
    )

    private companion object {
        const val MAX_HISTORY = 6
    }
}
