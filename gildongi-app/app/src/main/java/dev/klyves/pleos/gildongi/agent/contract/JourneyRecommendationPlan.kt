package dev.klyves.pleos.gildongi.agent.contract

internal class JourneyRecommendationPlan(
    val categories: List<PlaceRequest>,
    val preferred: Set<PlaceRequest>,
) {
    val commute: Boolean get() = categories.firstOrNull()?.commute == true
}
