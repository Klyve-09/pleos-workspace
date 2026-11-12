package dev.klyves.pleos.gildongi.input.command

import dev.klyves.pleos.gildongi.agent.contract.RecommendationStatus

internal enum class RecommendationStart(val feedback: RecommendationStatus? = null) {
    STARTED,
    BUSY,
    CONTEXT_CHANGED,
    NEEDS_PARKED,
    NEEDS_LOCATION(RecommendationStatus.NEEDS_LOCATION),
    NEEDS_MAP(RecommendationStatus.NEEDS_MAP),
    NEEDS_ROUTE(RecommendationStatus.NEEDS_ROUTE),
    UNAVAILABLE,
}
