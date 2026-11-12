package dev.klyves.pleos.gildongi.agent.travel

import dev.klyves.pleos.gildongi.agent.contract.GildongiAgentExecutor
import dev.klyves.pleos.gildongi.agent.contract.GildongiAgentInput
import dev.klyves.pleos.gildongi.agent.contract.GildongiAgentPreparation
import dev.klyves.pleos.gildongi.agent.contract.GildongiAgentResult
import dev.klyves.pleos.gildongi.agent.contract.GildongiPreparedRecommendation
import dev.klyves.pleos.gildongi.agent.contract.GildongiRecommendationAgent
import dev.klyves.pleos.gildongi.agent.contract.PlaceRequest
import dev.klyves.pleos.gildongi.agent.contract.RecommendationStatus
import dev.klyves.pleos.gildongi.agent.policy.GildongiRecommendationContextPolicy

/** Travel owns input readiness and its policy; the injected executor shares bounded provider work. */
internal class GildongiTravelAgent(private val executor: GildongiAgentExecutor) :
    GildongiRecommendationAgent {
    override val id = "travel"

    override fun priority(input: GildongiAgentInput): Int? = when (input.request) {
        PlaceRequest.PARKING, PlaceRequest.CONVENIENCE -> null
        PlaceRequest.CONTEXTUAL -> if (GildongiTravelPolicy.matches(
                input.snapshot.journey.context?.situationText.orEmpty(),
            )
        ) {
            100
        } else {
            0
        }
        else -> 100
    }

    override fun prepare(input: GildongiAgentInput): GildongiAgentPreparation {
        val origin = GildongiRecommendationContextPolicy.origin(input.snapshot, input.observedAt)
            ?: return GildongiAgentPreparation(rejection = RecommendationStatus.NEEDS_LOCATION)
        val plan = if (input.request == PlaceRequest.CONTEXTUAL) {
            GildongiTravelPolicy.plan(input.snapshot.journey.context?.situationText.orEmpty())
        } else {
            null
        }
        return GildongiAgentPreparation(
            GildongiPreparedRecommendation(origin, null, GildongiTravelPolicy, plan),
        )
    }

    override suspend fun recommend(
        input: GildongiAgentInput,
        prepared: GildongiPreparedRecommendation,
    ): GildongiAgentResult =
        GildongiAgentResult(input, id, prepared, executor.execute(input, prepared))
}
