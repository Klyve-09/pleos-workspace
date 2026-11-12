package dev.klyves.pleos.gildongi.agent.routing

import dev.klyves.pleos.gildongi.agent.contract.GildongiAgentInput
import dev.klyves.pleos.gildongi.agent.contract.GildongiRecommendationAgent

/** Agents are registered by the application; the runner and engine have no concrete Agent branches. */
internal class GildongiJourneyRouter(private val agents: List<GildongiRecommendationAgent>) {
    init {
        require(agents.map { it.id }.distinct().size == agents.size)
    }

    fun select(input: GildongiAgentInput): GildongiRecommendationAgent? = agents
        .mapNotNull { agent -> agent.priority(input)?.let { agent to it } }
        .maxByOrNull { it.second }?.first
}
