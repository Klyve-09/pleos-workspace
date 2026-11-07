package dev.klyves.pleos.gildongi.ui.home

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Local UI preview only. SDK data and recommendation generation are separate integration work. */
class HomeViewModel(private val savedState: SavedStateHandle) : ViewModel() {
    private val state = MutableStateFlow(
        HomeUiState(
            cardDismissed = savedState.get<Boolean>("cardDismissed") ?: false,
            recommendationIndex = (savedState.get<Int>("recommendationIndex") ?: 0)
                .mod(HomePreviewCards.size),
            savedRecommendationIds = savedState.get<ArrayList<String>>("savedRecommendationIds")
                ?.toSet().orEmpty(),
        ),
    )
    val uiState = state.asStateFlow()

    fun onJourneyContext(revision: Long) {
        if (savedState.get<Long>("journeyRevision") == revision) return
        savedState["journeyRevision"] = revision
        updateState(state.value.copy(cardDismissed = false))
    }

    fun applyVoiceCommand(event: dev.klyves.pleos.gildongi.voice.VoiceCommandEvent) {
        if (savedState.get<Long>("lastVoiceCommand") == event.id) return
        savedState["lastVoiceCommand"] = event.id
        when (event.command) {
            dev.klyves.pleos.gildongi.voice.VoiceCommand.SKIP -> nextRecommendation()
            dev.klyves.pleos.gildongi.voice.VoiceCommand.CLOSE_CARD -> updateState(
                state.value.copy(cardDismissed = true),
            )
            else -> Unit
        }
    }

    fun nextRecommendation() {
        val nextIndex = (state.value.recommendationIndex + 1).mod(HomePreviewCards.size)
        updateState(state.value.copy(recommendationIndex = nextIndex, cardDismissed = false))
    }

    fun toggleSavedRecommendation() {
        val current = state.value
        val saved = current.savedRecommendationIds.toMutableSet().apply {
            if (!add(current.recommendation.id)) remove(current.recommendation.id)
        }
        updateState(current.copy(savedRecommendationIds = saved))
    }

    private fun updateState(next: HomeUiState) {
        savedState["cardDismissed"] = next.cardDismissed
        savedState["recommendationIndex"] = next.recommendationIndex
        savedState["savedRecommendationIds"] = ArrayList(next.savedRecommendationIds)
        state.value = next
    }
}
