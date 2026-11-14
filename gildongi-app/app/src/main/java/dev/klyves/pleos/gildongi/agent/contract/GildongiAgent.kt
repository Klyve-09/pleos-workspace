package dev.klyves.pleos.gildongi.agent.contract

import dev.klyves.pleos.gildongi.context.event.TripEvent
import dev.klyves.pleos.gildongi.context.model.TripSnapshot
import dev.klyves.pleos.gildongi.context.model.TripTime

internal enum class GildongiRequestSource { SCREEN, GLEO, AUTOMATIC }

internal data class GildongiJourneySession(
    val journey: String,
    val revision: Long,
    val collection: Long,
    val route: Long?,
) {
    companion object {
        fun from(trip: TripSnapshot): GildongiJourneySession? = trip.journey.id?.takeIf {
            trip.collecting && trip.journey.context != null
        }?.let {
            GildongiJourneySession(
                it,
                trip.journey.revision,
                trip.session,
                trip.navigation.routeRevision,
            )
        }
    }
}

/** A request observes one immutable context; events are evidence, never automatic output commands. */
internal data class GildongiAgentInput(
    val requestId: Long,
    val session: GildongiJourneySession,
    val source: GildongiRequestSource,
    val request: PlaceRequest,
    val snapshot: TripSnapshot,
    val observedAt: TripTime,
    val events: List<TripEvent> = emptyList(),
    val discardedThrough: Long = 0,
    val recentPlaceIds: Set<String> = emptySet(),
)

internal data class GildongiPreparedRecommendation(
    val origin: PlacePoint,
    val destination: PlacePoint?,
    val policy: GildongiJourneyPolicy,
    val plan: JourneyRecommendationPlan? = null,
)

internal data class GildongiAgentPreparation(
    val prepared: GildongiPreparedRecommendation? = null,
    val rejection: RecommendationStatus? = null,
)

internal data class GildongiAgentResult(
    val input: GildongiAgentInput,
    val agentId: String,
    val prepared: GildongiPreparedRecommendation,
    val result: RecommendationResult,
    val voiceAllowed: Boolean = true,
)

internal interface GildongiAgentExecutor {
    suspend fun execute(
        input: GildongiAgentInput,
        prepared: GildongiPreparedRecommendation,
    ): RecommendationResult
}

internal interface GildongiRecommendationAgent {
    val id: String
    fun priority(input: GildongiAgentInput): Int?
    fun prepare(input: GildongiAgentInput): GildongiAgentPreparation
    suspend fun recommend(
        input: GildongiAgentInput,
        prepared: GildongiPreparedRecommendation,
    ): GildongiAgentResult
}

internal interface GildongiClock {
    fun now(): TripTime
}
