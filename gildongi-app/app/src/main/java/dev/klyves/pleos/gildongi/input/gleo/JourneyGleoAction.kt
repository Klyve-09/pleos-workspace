package dev.klyves.pleos.gildongi.input.gleo

import android.content.Context
import android.content.Intent
import android.os.SystemClock
import dev.klyves.pleos.gildongi.context.journey.JourneyContext
import dev.klyves.pleos.gildongi.input.command.ContinueFailure
import dev.klyves.pleos.gildongi.input.command.GildongiJourneyInput
import dev.klyves.pleos.gildongi.input.command.NavigationStart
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
    const val DESTINATION_NAME = "destinationName"
    const val MAX_DESTINATION_CHARS = 100
    private val spaces = Regex("\\s+")

    fun handle(
        context: Context,
        intent: Intent,
        journey: GildongiJourneyInput,
        onRecommend: (Long, (RecommendationStart) -> Unit) -> Unit = { _, complete ->
            complete(RecommendationStart.UNAVAILABLE)
        },
        // Called only after the new context has cleared the previous destination and route.
        onNavigate: (Long, String, (NavigationStart, String?) -> Unit) -> Unit = { _, _, complete ->
            complete(NavigationStart.UNAVAILABLE, null)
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
        var destination: String? = null
        val (status, message) = try {
            val parameters =
                GleoTransport.readParameters(intent, listOf(SITUATION_TEXT, DESTINATION_NAME))
            val text = parameters[SITUATION_TEXT]
            val rawDestination = parameters[DESTINATION_NAME]
            destination = (rawDestination as? String)?.trim()?.replace(spaces, " ")
                ?.takeIf(String::isNotEmpty)
            when {
                text == null || (text is String && text.isBlank()) ->
                    "asking" to "Please describe your current journey."
                text !is String -> "fail" to "The journey description must be a string."
                rawDestination != null && rawDestination !is String ->
                    "fail" to "The destination name must be a string."
                (destination?.length ?: 0) > MAX_DESTINATION_CHARS ->
                    "fail" to "The destination name must be up to 100 characters."
                else -> {
                    applied = journey.applySituation(text)
                    "success" to "The journey context has been applied."
                }
            }
        } catch (_: Exception) {
            "fail" to
                "The journey description could not be applied. Use a valid string of up to 200 characters."
        }
        val active = applied
        if (active != null) onContextChanged()
        val requested = destination
        if (active == null || requested == null) {
            respond(
                context,
                function,
                started,
                status,
                message,
                active?.revision,
                active.contextData(),
            )
            return
        }
        onNavigate(active.revision, requested) { result, placeName ->
            respond(
                context,
                function,
                started,
                status,
                "$message ${navigationMessage(result, placeName ?: requested)}",
                active.revision,
                active.contextData(
                    mapOf(
                        DESTINATION_NAME to requested,
                        "navigationState" to result.callbackState,
                    ),
                ),
            )
        }
    }

    private fun navigationMessage(result: NavigationStart, name: String): String = when (result) {
        NavigationStart.STARTED -> "Guidance to $name is starting."
        NavigationStart.PENDING -> "Guidance to $name will start when the map is ready."
        NavigationStart.NEEDS_PARKED ->
            "Guidance has not started. Please ask for guidance after parking the vehicle."
        NavigationStart.NEEDS_LOCATION ->
            "Guidance has not started because your current location is unavailable."
        NavigationStart.NEEDS_MAP -> "Guidance has not started because the map is unavailable."
        NavigationStart.NOT_FOUND -> "Guidance has not started because $name could not be found."
        NavigationStart.CONTEXT_CHANGED ->
            "Guidance has not started because a newer journey request replaced this one."
        NavigationStart.UNAVAILABLE -> "Guidance cannot be started right now."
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

    private fun JourneyContext?.contextData(
        extra: Map<String, Any> = emptyMap(),
    ): List<Map<String, Any>> = this?.let {
        listOf(
            mapOf(
                SITUATION_TEXT to it.situationText,
                "contextRevision" to it.revision,
                "recommendationState" to "context_received",
            ) + extra,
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
