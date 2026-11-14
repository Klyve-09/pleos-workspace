package dev.klyves.pleos.gildongi.app.recommendation

import dev.klyves.pleos.gildongi.agent.contract.GildongiAgentInput
import dev.klyves.pleos.gildongi.agent.contract.GildongiAgentResult
import dev.klyves.pleos.gildongi.agent.contract.GildongiClock
import dev.klyves.pleos.gildongi.agent.contract.GildongiJourneySession
import dev.klyves.pleos.gildongi.agent.contract.GildongiPreparedRecommendation
import dev.klyves.pleos.gildongi.agent.contract.GildongiRecommendationAgent
import dev.klyves.pleos.gildongi.agent.contract.GildongiRequestSource
import dev.klyves.pleos.gildongi.agent.contract.PlacePoint
import dev.klyves.pleos.gildongi.agent.contract.PlaceRequest
import dev.klyves.pleos.gildongi.agent.contract.RecommendationProviderError
import dev.klyves.pleos.gildongi.agent.contract.RecommendationResult
import dev.klyves.pleos.gildongi.agent.contract.RecommendationStatus
import dev.klyves.pleos.gildongi.agent.policy.GildongiRecommendationContextPolicy
import dev.klyves.pleos.gildongi.agent.routing.GildongiJourneyRouter
import dev.klyves.pleos.gildongi.context.engine.TripContextEngine
import dev.klyves.pleos.gildongi.context.model.TripSnapshot
import dev.klyves.pleos.gildongi.input.command.RecommendationStart
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import timber.log.Timber

internal data class GildongiRecommendationReadiness(
    val parked: Boolean,
    val sdkReady: Boolean,
    val mapReady: Boolean,
)

/** Owns only request admission, one in-flight job, cancellation and result identity checks. */
internal class GildongiRecommendationRunner(
    private val scope: CoroutineScope,
    private val context: () -> TripContextEngine.State,
    private val readiness: () -> GildongiRecommendationReadiness,
    private val clock: GildongiClock,
    private val nextId: () -> Long,
    private val router: GildongiJourneyRouter,
    private val onStatus: (RecommendationStatus) -> Unit,
    private val onResult: (GildongiAgentResult) -> Unit,
    private val recentPlaceIds: (
        GildongiJourneySession,
        PlacePoint?,
    ) -> Set<String> = { _, _ -> emptySet() },
) {
    private class Pending(
        val input: GildongiAgentInput,
        val agent: GildongiRecommendationAgent,
        val prepared: GildongiPreparedRecommendation,
        var voiceAllowed: Boolean = true,
    )

    private var pending: Pending? = null
    private var job: Job? = null
    val isRunning: Boolean get() = pending != null

    fun start(
        kind: PlaceRequest,
        expectedRevision: Long,
        source: GildongiRequestSource,
    ): RecommendationStart {
        val observed = context()
        val current = observed.snapshot
        if (current.journey.context?.revision !=
            expectedRevision
        ) {
            return RecommendationStart.CONTEXT_CHANGED
        }
        val session =
            GildongiJourneySession.from(current) ?: return RecommendationStart.NEEDS_PARKED
        val available = readiness()
        if (!GildongiRecommendationContextPolicy.canInteract(
                current,
                available.parked,
            )
        ) {
            return RecommendationStart.NEEDS_PARKED
        }
        // An explicit request takes priority over a foreground refresh.
        if (source != GildongiRequestSource.AUTOMATIC) cancelAutomatic()
        if (isRunning) return RecommendationStart.BUSY
        val now = clock.now()
        if (GildongiRecommendationContextPolicy.origin(current, now) ==
            null
        ) {
            return RecommendationStart.NEEDS_LOCATION
        }
        if (!available.sdkReady || !available.mapReady) return RecommendationStart.NEEDS_MAP
        val observedInput =
            GildongiAgentInput(
                0,
                session,
                source,
                kind,
                current,
                now,
                observed.recentEvents.toList(),
                observed.discardedThrough,
            )
        val agent = router.select(observedInput) ?: return RecommendationStart.UNAVAILABLE
        val preparation = agent.prepare(observedInput)
        val prepared = preparation.prepared ?: return when (preparation.rejection) {
            RecommendationStatus.NEEDS_LOCATION -> RecommendationStart.NEEDS_LOCATION
            RecommendationStatus.NEEDS_ROUTE -> RecommendationStart.NEEDS_ROUTE
            else -> RecommendationStart.UNAVAILABLE
        }
        val started = Pending(
            observedInput.copy(
                requestId = nextId(),
                recentPlaceIds = recentPlaceIds(session, prepared.destination),
            ),
            agent,
            prepared,
        )
        pending = started
        onStatus(RecommendationStatus.SEARCHING)
        job = scope.launch {
            val began = clock.now().elapsedMillis
            val completed = try {
                agent.recommend(started.input, prepared)
            } catch (error: RecommendationProviderError) {
                Timber.tag(
                    "GildongiRecommendation",
                ).i(
                    "request=%d provider=%s code=%s",
                    started.input.requestId,
                    error.provider,
                    error.code,
                )
                val status = if (error.code in
                    listOf(401, 403)
                ) {
                    RecommendationStatus.NEEDS_KEY
                } else {
                    RecommendationStatus.UNAVAILABLE
                }
                GildongiAgentResult(started.input, agent.id, prepared, RecommendationResult(status))
            }
            if (pending !== started) return@launch
            pending = null
            job = null
            if (completed.input != started.input ||
                completed.agentId != agent.id ||
                completed.prepared != prepared ||
                !isCurrent(started.input, prepared)
            ) {
                onStatus(RecommendationStatus.IDLE)
                return@launch
            }
            Timber.tag("GildongiRecommendation").i(
                "request=%d agent=%s source=%s status=%s totalMs=%d",
                started.input.requestId,
                agent.id,
                started.input.source,
                completed.result.status,
                clock.now().elapsedMillis - began,
            )
            onResult(completed.copy(voiceAllowed = started.voiceAllowed))
        }
        return RecommendationStart.STARTED
    }

    fun onTripUpdated(current: TripSnapshot = context().snapshot) {
        val running = pending ?: return
        if (!GildongiRecommendationContextPolicy.canInteract(current, readiness().parked)) {
            if (running.input.source == GildongiRequestSource.AUTOMATIC) {
                cancelAutomatic()
                return
            }
            running.voiceAllowed =
                false
        }
        if (!isCurrent(running.input, running.prepared)) {
            clear()
            onStatus(RecommendationStatus.IDLE)
        }
    }

    fun isCurrent(input: GildongiAgentInput, prepared: GildongiPreparedRecommendation): Boolean {
        val current = context().snapshot
        return GildongiRecommendationContextPolicy.hasCurrentSession(input.session, current) &&
            readiness().sdkReady &&
            (
                GildongiRecommendationContextPolicy.origin(
                    current,
                    clock.now(),
                )?.distanceTo(prepared.origin)
                    ?: Float.POSITIVE_INFINITY
                ) <=
            100 &&
            (
                prepared.destination == null ||
                    GildongiRecommendationContextPolicy.commuteDestination(current) ==
                    prepared.destination
                )
    }

    fun clear() {
        pending = null
        job?.cancel()
        job = null
    }

    fun cancelAutomatic(): Boolean {
        if (pending?.input?.source != GildongiRequestSource.AUTOMATIC) return false
        clear()
        onStatus(RecommendationStatus.IDLE)
        return true
    }
}
