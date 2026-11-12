package dev.klyves.pleos.gildongi.ui.contract

import dev.klyves.pleos.gildongi.agent.contract.PlaceRequest
import dev.klyves.pleos.gildongi.output.recommendation.RecommendationAction
import dev.klyves.pleos.gildongi.output.recommendation.RecommendationOutput
import kotlinx.coroutines.flow.StateFlow

/** The screen renders this state and emits commands; it never owns recommendation execution. */
internal interface GildongiRecommendationUi {
    val state: StateFlow<RecommendationOutput>
    fun search(kind: PlaceRequest, expectedRevision: Long)
    fun showSummary(expectedRevision: Long)
    fun showChecklist(expectedRevision: Long)
    fun act(action: RecommendationAction, id: Long, revision: Long)
    fun dismissConfirmation(id: Long)
    fun confirmDestination(id: Long)
}
