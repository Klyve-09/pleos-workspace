package dev.klyves.pleos.gildongi.output.speech

import android.content.Context
import dev.klyves.pleos.gildongi.R
import dev.klyves.pleos.gildongi.context.engine.TripContextEngine
import dev.klyves.pleos.gildongi.output.navigation.GildongiNavigationState
import dev.klyves.pleos.gildongi.output.recommendation.RecommendationCard
import dev.klyves.pleos.gildongi.output.recommendation.RecommendationCardEntry
import dev.klyves.pleos.gildongi.output.recommendation.RecommendationOutput
import dev.klyves.pleos.kakaonavi.NavigationState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** Owns recommendation speech lifetime and arbitration with navigation prompts. */
internal class GildongiRecommendationSpeechController(
    private val context: Context,
    private val scope: CoroutineScope,
    private val navigation: StateFlow<GildongiNavigationState>,
    private val trip: StateFlow<TripContextEngine.State>,
    private val recommendationOutput: () -> StateFlow<RecommendationOutput>,
    private val stillCurrent: (Long) -> Boolean,
    private val speech: GildongiSpeechOutput,
) {
    private var voiceReplyJob: Job? = null

    fun cancelPendingReply() {
        voiceReplyJob?.cancel()
    }

    fun readRecommendation(entry: RecommendationCardEntry) {
        if (!canReadWithNavigation()) return
        val text = when (val card = entry.card) {
            is RecommendationCard.Place -> {
                val detour = card.place.detour
                val facts = detour ?: card.place.road
                context.getString(
                    if (detour ==
                        null
                    ) {
                        R.string.recommendation_speak_road
                    } else {
                        R.string.recommendation_speak_detour
                    },
                    card.place.place.name,
                    facts.meters,
                    facts.seconds,
                )
            }
            is RecommendationCard.Summary -> context.getString(
                R.string.recommendation_speak_summary,
                card.destination,
                card.remainingMeters,
                card.remainingSeconds,
            )
            is RecommendationCard.Checklist -> return
        }
        speech.speakRecommendation(text.take(260)) {
            canReadWithNavigation() && stillCurrent(entry.id)
        }
    }

    fun canReadWithNavigation(): Boolean = navigation.value.navigation.phase !in
        setOf(NavigationState.Phase.ROUTING, NavigationState.Phase.GUIDING)

    fun readVoiceReply(reply: RecommendationVoiceReply) {
        voiceReplyJob?.cancel()
        voiceReplyJob = scope.launch {
            // Let an already playing navigation prompt finish, but never queue a stale reply.
            withTimeoutOrNull(3_000L) {
                combine(navigation, trip, recommendationOutput()) { _, _, _ -> Unit }
                    .first { !reply.isCurrent() || canReadVoiceReply() }
            } ?: return@launch
            speech.speakRecommendation(context.voiceReplyText(reply), fromGleo = true) {
                reply.isCurrent() && canReadVoiceReply()
            }
        }
    }

    private fun canReadVoiceReply(): Boolean = navigation.value.navigation.let {
        it.phase == NavigationState.Phase.READY ||
            (it.phase == NavigationState.Phase.GUIDING && it.guidanceAudioPlaying == false)
    }

    fun stop() {
        voiceReplyJob?.cancel()
        speech.stopSpeech()
    }
}
