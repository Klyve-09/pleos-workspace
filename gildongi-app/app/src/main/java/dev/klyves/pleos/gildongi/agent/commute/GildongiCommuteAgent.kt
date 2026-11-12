package dev.klyves.pleos.gildongi.agent.commute

import dev.klyves.pleos.gildongi.agent.contract.GildongiAgentExecutor
import dev.klyves.pleos.gildongi.agent.contract.GildongiAgentInput
import dev.klyves.pleos.gildongi.agent.contract.GildongiAgentPreparation
import dev.klyves.pleos.gildongi.agent.contract.GildongiAgentResult
import dev.klyves.pleos.gildongi.agent.contract.GildongiPreparedRecommendation
import dev.klyves.pleos.gildongi.agent.contract.GildongiRecommendationAgent
import dev.klyves.pleos.gildongi.agent.contract.PlaceRequest
import dev.klyves.pleos.gildongi.agent.contract.RecommendationStatus
import dev.klyves.pleos.gildongi.agent.policy.GildongiRecommendationContextPolicy

/** Commute requires a confirmed destination and valid route progress, using the same result contract. */
internal class GildongiCommuteAgent(private val executor: GildongiAgentExecutor) :
    GildongiRecommendationAgent {
    override val id = "commute"

    override fun priority(input: GildongiAgentInput): Int? = when (input.request) {
        PlaceRequest.PARKING, PlaceRequest.CONVENIENCE -> 100
        PlaceRequest.CONTEXTUAL -> if (GildongiCommutePolicy.matches(
                input.snapshot.journey.context?.situationText.orEmpty(),
            )
        ) {
            50
        } else {
            null
        }
        else -> null
    }

    override fun prepare(input: GildongiAgentInput): GildongiAgentPreparation {
        val origin = GildongiRecommendationContextPolicy.origin(input.snapshot, input.observedAt)
            ?: return GildongiAgentPreparation(rejection = RecommendationStatus.NEEDS_LOCATION)
        val destination = GildongiRecommendationContextPolicy.commuteDestination(input.snapshot)
            ?: return GildongiAgentPreparation(rejection = RecommendationStatus.NEEDS_ROUTE)
        val plan = if (input.request ==
            PlaceRequest.CONTEXTUAL
        ) {
            GildongiCommutePolicy.plan()
        } else {
            null
        }
        return GildongiAgentPreparation(
            GildongiPreparedRecommendation(origin, destination, GildongiCommutePolicy, plan),
        )
    }

    override suspend fun recommend(
        input: GildongiAgentInput,
        prepared: GildongiPreparedRecommendation,
    ): GildongiAgentResult =
        GildongiAgentResult(input, id, prepared, executor.execute(input, prepared))
}
