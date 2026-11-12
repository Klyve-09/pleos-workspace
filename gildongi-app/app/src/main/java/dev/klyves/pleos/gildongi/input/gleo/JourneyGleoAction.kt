package dev.klyves.pleos.gildongi.input.gleo

import android.content.Context
import android.content.Intent
import android.os.SystemClock
import dev.klyves.pleos.gildongi.context.journey.JourneyContext
import dev.klyves.pleos.gildongi.input.command.ContinueFailure
import dev.klyves.pleos.gildongi.input.command.GildongiJourneyInput
import dev.klyves.pleos.gildongi.input.command.RecommendationStart
import dev.klyves.pleos.gleo.GleoTransport
import org.json.JSONObject
import timber.log.Timber

/** Only transport and acknowledgement live here; journey and recommendation state stay in the app. */
internal object JourneyGleoAction {
    const val FUNCTION = "OPEN_JOURNEY_CONTEXT"
    const val CONTINUE_FUNCTION = "CONTINUE_JOURNEY_CONTEXT"
    const val RECOMMEND_FUNCTION = "RECOMMEND_CURRENT_JOURNEY"
    const val SITUATION_TEXT = "situationText"

    fun handle(
        context: Context,
        intent: Intent,
        journey: GildongiJourneyInput,
        onRecommend: (Long, (RecommendationStart) -> Unit) -> Unit = { _, complete ->
            complete(RecommendationStart.UNAVAILABLE)
        },
        onContextChanged: () -> Unit = {},
    ) {
        val function = GleoTransport.normalizeAction(
            intent.action,
            context.packageName,
            listOf(FUNCTION, CONTINUE_FUNCTION, RECOMMEND_FUNCTION),
        ) ?: return
        val started = SystemClock.elapsedRealtime()
        if (function == RECOMMEND_FUNCTION) {
            journey.dismissStartupPrompt()
            recommend(context, started, journey.state.value.active, onRecommend)
            return
        }
        journey.receivedGleoRequest()
        if (function == CONTINUE_FUNCTION) {
            val previous = journey.state.value.active
            journey.continueJourney { applied, failure ->
                if (applied != null && applied != previous) onContextChanged()
                respond(
                    context,
                    function,
                    started,
                    when {
                        applied != null -> "success"
                        failure != ContinueFailure.NONE -> "fail"
                        else -> "asking"
                    },
                    when {
                        applied != null ->
                            "The journey context is active. " +
                                "Navigation has not been restarted."
                        failure == ContinueFailure.SUPERSEDED ->
                            "A newer journey request has superseded this request."
                        failure == ContinueFailure.READ_FAILED ->
                            "The previous journey could not be loaded. " +
                                "Please describe your current journey."
                        else ->
                            "There is no previous journey to continue. " +
                                "Please describe your current journey."
                    },
                    revision = applied?.revision,
                    data = applied.contextData(),
                )
            }
            return
        }
        var applied: JourneyContext? = null
        val (status, message) = try {
            val text = GleoTransport.readParameters(intent, listOf(SITUATION_TEXT))[SITUATION_TEXT]
            when {
                text == null || (text is String && text.isBlank()) ->
                    "asking" to "Please describe your current journey."
                text !is String -> "fail" to "The journey description must be a string."
                else -> {
                    applied = journey.applySituation(text)
                    "success" to "The journey context has been applied."
                }
            }
        } catch (_: Exception) {
            "fail" to
                "The journey description could not be applied. Use a valid string of up to 200 characters."
        }
        if (applied != null) onContextChanged()
        respond(
            context,
            function,
            started,
            status,
            message,
            applied?.revision,
            applied.contextData(),
        )
    }

    private fun recommend(
        context: Context,
        started: Long,
        active: JourneyContext?,
        onRecommend: (Long, (RecommendationStart) -> Unit) -> Unit,
    ) {
        if (active == null) {
            respond(
                context,
                RECOMMEND_FUNCTION,
                started,
                "asking",
                "Please describe your current journey or ask to continue your previous journey.",
            )
            return
        }
        onRecommend(active.revision) { result ->
            val (status, message) = when (result) {
                RecommendationStart.STARTED ->
                    "success" to "Gildongi App is looking for a recommendation for your journey."
                RecommendationStart.BUSY ->
                    "fail" to
                        "Gildongi App is already looking for a recommendation."
                RecommendationStart.CONTEXT_CHANGED ->
                    "fail" to
                        "The journey changed. Please ask again for the current journey."
                RecommendationStart.NEEDS_PARKED ->
                    "fail" to
                        "Please ask for a recommendation after parking the vehicle."
                RecommendationStart.NEEDS_LOCATION ->
                    "fail" to
                        "Your current location is unavailable. Please try again when it is ready."
                RecommendationStart.NEEDS_MAP ->
                    "fail" to
                        "The map is unavailable. Please try again when it is ready."
                RecommendationStart.NEEDS_ROUTE ->
                    "asking" to
                        "Please confirm a destination and wait for an arrival estimate."
                RecommendationStart.UNAVAILABLE ->
                    "fail" to
                        "Gildongi App cannot start a recommendation right now."
            }
            val data = if (result == RecommendationStart.STARTED) {
                listOf(
                    mapOf(
                        "contextRevision" to active.revision,
                        "recommendationState" to "searching",
                    ),
                )
            } else {
                emptyList()
            }
            respond(
                context,
                RECOMMEND_FUNCTION,
                started,
                status,
                message,
                active.revision,
                data,
                // The app reads the result once its search and route checks finish.
                mode = if (result == RecommendationStart.STARTED) "silent" else "voice",
            )
        }
    }

    private fun JourneyContext?.contextData(): List<Map<String, Any>> = this?.let {
        listOf(
            mapOf(
                SITUATION_TEXT to it.situationText,
                "contextRevision" to it.revision,
                "recommendationState" to "context_received",
            ),
        )
    }.orEmpty()

    private fun respond(
        context: Context,
        function: String,
        started: Long,
        status: String,
        message: String,
        revision: Long? = null,
        data: List<Map<String, Any>> = emptyList(),
        mode: String = "voice",
    ) {
        val response = GleoTransport.createCallback(function, status, message, mode, data)
        val dispatched = runCatching { GleoTransport.sendCallback(context, response) }.isSuccess
        Timber.tag("GildongiGleo").i(
            "%s",
            JSONObject().put("functionName", function).put("status", status)
                .put("callbackDispatched", dispatched).put("contextRevision", revision)
                .put("elapsedMs", SystemClock.elapsedRealtime() - started).toString(),
        )
    }
}
