package dev.klyves.pleos.gildongi.integration.gleo

import android.content.Context
import android.content.Intent
import android.os.SystemClock
import dev.klyves.pleos.gildongi.journey.ContinueFailure
import dev.klyves.pleos.gildongi.journey.JourneyContext
import dev.klyves.pleos.gildongi.journey.JourneyContextViewModel
import dev.klyves.pleos.gleo.GleoTransport
import org.json.JSONObject
import timber.log.Timber

/** Only transport and acknowledgement live here; journey and recommendation state stay in the app. */
object JourneyGleoAction {
    const val FUNCTION = "OPEN_JOURNEY_CONTEXT"
    const val CONTINUE_FUNCTION = "CONTINUE_JOURNEY_CONTEXT"
    const val SITUATION_TEXT = "situationText"

    fun handle(
        context: Context,
        intent: Intent,
        journey: JourneyContextViewModel,
        onContextChanged: () -> Unit = {},
    ) {
        val function = GleoTransport.normalizeAction(
            intent.action,
            context.packageName,
            listOf(FUNCTION, CONTINUE_FUNCTION),
        ) ?: return
        val started = SystemClock.elapsedRealtime()
        journey.receivedGleoRequest()
        if (function == CONTINUE_FUNCTION) {
            val previous = journey.state.value.active
            journey.continueJourney { applied, failure ->
                if (applied != null && applied != previous) onContextChanged()
                respond(
                    context,
                    function,
                    started,
                    applied,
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
        respond(context, function, started, applied, status, message)
    }

    private fun respond(
        context: Context,
        function: String,
        started: Long,
        applied: JourneyContext?,
        status: String,
        message: String,
    ) {
        val data: List<Map<String, Any>> = applied?.let {
            listOf(
                mapOf(
                    SITUATION_TEXT to it.situationText,
                    "contextRevision" to it.revision,
                    "recommendationState" to "context_received",
                ),
            )
        }.orEmpty()
        val response = GleoTransport.createCallback(function, status, message, "voice", data)
        val dispatched = runCatching { GleoTransport.sendCallback(context, response) }.isSuccess
        Timber.tag("GildongiGleo").i(
            "%s",
            JSONObject().put("functionName", function).put("status", status)
                .put("callbackDispatched", dispatched).put("contextRevision", applied?.revision)
                .put("elapsedMs", SystemClock.elapsedRealtime() - started).toString(),
        )
    }
}
