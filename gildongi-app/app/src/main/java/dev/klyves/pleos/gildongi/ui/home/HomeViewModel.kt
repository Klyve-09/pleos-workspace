package dev.klyves.pleos.gildongi.ui.home

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import dev.klyves.pleos.gildongi.ui.preview.HomePreviewCards
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Local UI preview only. SDK data and recommendation generation are separate integration work. */
class HomeViewModel(private val savedState: SavedStateHandle) : ViewModel() {
    private val state = MutableStateFlow(
        HomeUiState(
            recommendationIndex = (savedState.get<Int>("recommendationIndex") ?: 0)
                .mod(HomePreviewCards.size),
            savedRecommendationIds = savedState.get<ArrayList<String>>("savedRecommendationIds")
                ?.toSet().orEmpty(),
        ),
    )
    val uiState = state.asStateFlow()

    fun nextRecommendation() {
        val nextIndex = (state.value.recommendationIndex + 1).mod(HomePreviewCards.size)
        updateState(state.value.copy(recommendationIndex = nextIndex))
    }

    fun toggleSavedRecommendation() {
        val current = state.value
        val saved = current.savedRecommendationIds.toMutableSet().apply {
            if (!add(current.recommendation.id)) remove(current.recommendation.id)
        }
        updateState(current.copy(savedRecommendationIds = saved))
    }

    private fun updateState(next: HomeUiState) {
        savedState["recommendationIndex"] = next.recommendationIndex
        savedState["savedRecommendationIds"] = ArrayList(next.savedRecommendationIds)
        state.value = next
    }
}
