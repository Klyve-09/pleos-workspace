package dev.klyves.pleos.gildongi.integration.gleo

import android.content.Context
import android.content.Intent
import android.os.SystemClock
import dev.klyves.pleos.gildongi.journey.JourneyContext
import dev.klyves.pleos.gildongi.journey.JourneyContextViewModel
import dev.klyves.pleos.gleo.GleoTransport
import org.json.JSONObject
import timber.log.Timber

/** Only transport and acknowledgement live here; journey and recommendation state stay in the app. */
object JourneyGleoAction {
    const val FUNCTION = "OPEN_JOURNEY_CONTEXT"
    const val SITUATION_TEXT = "situationText"

    fun handle(context: Context, intent: Intent, journey: JourneyContextViewModel) {
        if (GleoTransport.normalizeAction(intent.action, context.packageName, listOf(FUNCTION)) ==
            null
        ) {
            return
        }
        val started = SystemClock.elapsedRealtime()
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
        val data: List<Map<String, Any>> = applied?.let {
            listOf(
                mapOf(
                    SITUATION_TEXT to it.situationText,
                    "contextRevision" to it.revision,
                    "recommendationState" to "context_received",
                ),
            )
        }.orEmpty()
        val response = GleoTransport.createCallback(FUNCTION, status, message, "voice", data)
        val dispatched = runCatching { GleoTransport.sendCallback(context, response) }.isSuccess
        Timber.tag("GildongiGleo").i(
            "%s",
            JSONObject().put("functionName", FUNCTION).put("status", status)
                .put("callbackDispatched", dispatched).put("contextRevision", applied?.revision)
                .put("elapsedMs", SystemClock.elapsedRealtime() - started).toString(),
        )
    }
}
