package dev.klyves.pleos.gildongi.agent.commute

import dev.klyves.pleos.gildongi.agent.contract.GildongiJourneyPolicy
import dev.klyves.pleos.gildongi.agent.contract.GildongiPlaceQuery
import dev.klyves.pleos.gildongi.agent.contract.GildongiRouteValidation
import dev.klyves.pleos.gildongi.agent.contract.JourneyRecommendationPlan
import dev.klyves.pleos.gildongi.agent.contract.PlacePoint
import dev.klyves.pleos.gildongi.agent.contract.PlaceRequest
import dev.klyves.pleos.gildongi.agent.contract.RoadEstimate
import dev.klyves.pleos.gildongi.agent.policy.GildongiLookupPolicy

/** Commute destination lookups and maximum detour; no destination is inferred from speech. */
internal object GildongiCommutePolicy : GildongiJourneyPolicy {
    override val searchRadiusMeters = 500
    override val routeValidation = GildongiRouteValidation(4_000, 100)

    override fun query(kind: PlaceRequest, center: PlacePoint): GildongiPlaceQuery =
        GildongiPlaceQuery(kind, center, searchRadiusMeters, GildongiLookupPolicy.keyword(kind))

    override fun accepts(estimate: RoadEstimate): Boolean =
        estimate.meters <= 500 && estimate.seconds <= 120

    fun matches(situationText: String): Boolean = commute.containsMatchIn(situationText)

    fun plan(): JourneyRecommendationPlan = JourneyRecommendationPlan(
        listOf(PlaceRequest.PARKING, PlaceRequest.CONVENIENCE),
        setOf(PlaceRequest.PARKING, PlaceRequest.CONVENIENCE),
    )

    private val commute =
        Regex("출근|퇴근|통근|\\b(?:commut(?:e|ing)|(?:to|from) work)\\b", RegexOption.IGNORE_CASE)
}
