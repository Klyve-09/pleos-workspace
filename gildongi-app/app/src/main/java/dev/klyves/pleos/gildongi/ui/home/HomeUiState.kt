package dev.klyves.pleos.gildongi.ui.home

import dev.klyves.pleos.gildongi.agent.contract.RecommendationContext
import dev.klyves.pleos.gildongi.context.journey.JourneyContext
import dev.klyves.pleos.gildongi.context.journey.JourneyEntryState
import dev.klyves.pleos.gildongi.output.status.GildongiServiceState
import dev.klyves.pleos.gildongi.ui.preview.HomePreviewCard
import dev.klyves.pleos.gildongi.ui.preview.HomePreviewCards

data class HomeUiState(
    val services: GildongiServiceState = GildongiServiceState(),
    val recommendationIndex: Int = 0,
    val savedRecommendationIds: Set<String> = emptySet(),
    val entry: JourneyEntryState = JourneyEntryState(),
    val preview: Boolean = false,
) {
    val journeyContext: JourneyContext? get() = entry.active
    val recommendation: HomePreviewCard get() = HomePreviewCards[recommendationIndex]
    val isRecommendationSaved: Boolean get() = recommendation.id in savedRecommendationIds
    val recommendationContext: RecommendationContext?
        get() = journeyContext?.let(RecommendationContext::from)
}
