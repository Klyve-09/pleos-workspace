package dev.klyves.pleos.gildongi.app.recommendation

import dev.klyves.pleos.gildongi.agent.contract.GildongiClock
import dev.klyves.pleos.gildongi.agent.contract.GildongiJourneySession
import dev.klyves.pleos.gildongi.agent.contract.RecommendationStatus
import dev.klyves.pleos.gildongi.agent.policy.GildongiRecommendationContextPolicy
import dev.klyves.pleos.gildongi.context.model.TripMotion
import dev.klyves.pleos.gildongi.context.model.TripSnapshot
import dev.klyves.pleos.gildongi.input.command.RecommendationStart
import dev.klyves.pleos.gildongi.output.recommendation.RecommendationOutput

/** Foreground admission policy. Provider work and result validation remain in the Runner. */
internal class GildongiParkedRecommendations(
    private val clock: GildongiClock,
    private val start: (Long) -> RecommendationStart,
    private val onWaiting: (RecommendationStatus) -> Unit,
) {
    private var session: GildongiJourneySession? = null
    private var parkedSince: Long? = null
    private var attempted = false

    fun update(trip: TripSnapshot, allowed: Boolean, output: RecommendationOutput) {
        val current = GildongiJourneySession.from(trip)
        if (session != current || trip.motion in setOf(TripMotion.MOVING, TripMotion.SIGNAL_WAIT)) {
            session = current
            attempted = false
            parkedSince = null
        }
        if (current == null ||
            !allowed ||
            !GildongiRecommendationContextPolicy.canInteract(trip, parked = true)
        ) {
            pause()
            return
        }
        if (output.status == RecommendationStatus.SEARCHING) {
            attempted = true
            pause()
            return
        }
        if (output.current != null) {
            // A verified card can be replaced after expiry, including an explicitly requested card.
            attempted = false
            pause()
            return
        }
        if (attempted) return
        val now = clock.now().elapsedMillis
        val since = parkedSince ?: now.also { parkedSince = it }
        if (now - since < 1_500L) return
        when (val result = start(current.revision)) {
            RecommendationStart.STARTED -> attempted = true
            RecommendationStart.BUSY -> Unit
            RecommendationStart.NEEDS_LOCATION,
            RecommendationStart.NEEDS_MAP,
            RecommendationStart.NEEDS_ROUTE,
            -> result.feedback?.let(onWaiting)
            RecommendationStart.NEEDS_PARKED,
            RecommendationStart.CONTEXT_CHANGED,
            -> pause()
            RecommendationStart.UNAVAILABLE -> {
                attempted = true
                onWaiting(RecommendationStatus.UNAVAILABLE)
            }
        }
    }

    fun pause(retry: Boolean = false) {
        parkedSince = null
        if (retry) attempted = false
    }
}
