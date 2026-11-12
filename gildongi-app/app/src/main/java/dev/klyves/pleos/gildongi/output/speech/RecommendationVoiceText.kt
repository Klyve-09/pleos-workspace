package dev.klyves.pleos.gildongi.output.speech

import android.content.Context
import dev.klyves.pleos.gildongi.R
import dev.klyves.pleos.gildongi.agent.contract.PlaceRequest
import dev.klyves.pleos.gildongi.agent.contract.RecommendationStatus
import dev.klyves.pleos.gildongi.output.presentation.label

/** Read the selected place and one short reason from the same facts used to build its card. */
internal fun Context.voiceReplyText(reply: RecommendationVoiceReply): String {
    val place = reply.place ?: return getString(
        when (reply.status) {
            RecommendationStatus.NO_PLACE -> R.string.recommendation_no_place
            RecommendationStatus.DEFERRED -> R.string.recommendation_deferred
            else -> R.string.recommendation_unavailable
        },
    )
    val name = place.place.name
    val detour = place.detour
    if (detour != null) {
        return if (detour.seconds == 0) {
            getString(R.string.recommendation_voice_no_extra_time, name)
        } else {
            getString(R.string.recommendation_voice_detour, name, voiceDuration(detour.seconds))
        }
    }
    val duration = voiceDuration(place.road.seconds)
    val event = place.place.tour?.event
    return when {
        event?.daysUntilStart == 0 -> getString(R.string.recommendation_voice_today, name, duration)
        event != null -> getString(
            R.string.recommendation_voice_upcoming,
            name,
            resources.getQuantityString(
                R.plurals.recommendation_voice_days,
                event.daysUntilStart,
                event.daysUntilStart,
            ),
            duration,
        )
        place.matchesContext -> getString(
            R.string.recommendation_voice_context,
            name,
            getString(
                if (place.category == PlaceRequest.LODGING) {
                    R.string.recommendation_voice_lodging
                } else {
                    place.place.tour?.type?.label ?: place.category.label
                },
            ),
            duration,
        )
        else -> getString(R.string.recommendation_voice_nearby, name, duration)
    }
}

private fun Context.voiceDuration(seconds: Int): String = if (seconds < 60) {
    val count = seconds.coerceAtLeast(1)
    resources.getQuantityString(R.plurals.recommendation_voice_seconds, count, count)
} else {
    val count = (seconds + 30) / 60
    resources.getQuantityString(R.plurals.recommendation_voice_minutes, count, count)
}
