package dev.klyves.pleos.gildongi.app.recommendation

import dev.klyves.pleos.gildongi.agent.contract.GildongiJourneySession
import dev.klyves.pleos.gildongi.agent.contract.GildongiVehicleAgentInput
import dev.klyves.pleos.gildongi.agent.contract.GildongiVehicleAgentResult
import dev.klyves.pleos.gildongi.agent.contract.PlaceRequest
import dev.klyves.pleos.gildongi.agent.vehicle.GildongiVehicleAgent
import dev.klyves.pleos.gildongi.context.journey.JourneyEntryPhase
import dev.klyves.pleos.gildongi.context.model.TripSnapshot
import dev.klyves.pleos.gildongi.context.model.TripTime
import dev.klyves.pleos.gildongi.output.recommendation.VehicleAdviceOutput
import dev.klyves.pleos.gildongi.output.recommendation.VehicleAdvicePhase
import dev.klyves.pleos.gildongi.ui.contract.GildongiVehicleRecommendationUi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Evaluates voice advice during a journey while keeping every UI action parked-only. */
internal class GildongiVehicleRecommendations(
    private val agent: GildongiVehicleAgent,
    private val snapshot: () -> TripSnapshot,
    private val now: () -> TripTime,
    private val parked: () -> Boolean,
    private val adviceAllowed: () -> Boolean,
    private val speechAllowed: () -> Boolean,
    private val speak: (VehicleAdviceOutput, () -> Boolean) -> Unit,
    private val lookup: (PlaceRequest, Long) -> Unit,
) : GildongiVehicleRecommendationUi {
    private val mutableState = MutableStateFlow(VehicleAdviceOutput())
    override val state = mutableState.asStateFlow()

    // Automatic speech follows policy priority, independently of the card selected while parked.
    val automaticAdvice: VehicleAdviceOutput get() = state.value.copy(index = 0, canRead = false)

    fun onTripUpdated() {
        val trip = snapshot()
        if (!trip.collecting || !adviceAllowed()) {
            clear()
            return
        }
        val session = GildongiJourneySession.from(trip)
        if (session == null || trip.journey.phase != JourneyEntryPhase.ACTIVE) {
            mutableState.value = VehicleAdviceOutput(
                if (trip.journey.phase == JourneyEntryPhase.CONFIRMING_PREVIOUS) {
                    VehicleAdvicePhase.CONFIRMING_PREVIOUS
                } else {
                    VehicleAdvicePhase.NEEDS_CONTEXT
                },
            )
            return
        }
        val time = now()
        val result = agent.recommend(GildongiVehicleAgentInput(session, trip, time))
        val phase = result.phase
        val previous = state.value
        val last = previous.result
        val sameSession = last?.input?.session == session
        val unchanged = sameSession &&
            previous.phase == phase &&
            last != null &&
            time.elapsedMillis - last.input.observedAt.elapsedMillis in 0..30_000 &&
            last.proposals == result.proposals &&
            last.availableEvidence == result.availableEvidence
        val selectedKind = previous.proposal?.kind.takeIf {
            sameSession && last?.proposals == result.proposals
        }
        mutableState.value = VehicleAdviceOutput(
            phase,
            if (unchanged) last else result,
            index = result.proposals.indexOfFirst { it.kind == selectedKind }.coerceAtLeast(0),
            canRead = phase == VehicleAdvicePhase.READY && parked() && speechAllowed(),
        )
    }

    override fun next() {
        val result = current() ?: return
        mutableState.value =
            state.value.copy(index = (state.value.index + 1) % result.proposals.size)
    }

    override fun read() {
        val result = current() ?: return
        val selected = state.value
        if (!speechAllowed()) return
        speak(selected) {
            parked() &&
                isCurrent(result) &&
                speechAllowed() &&
                state.value.proposal == selected.proposal
        }
    }

    override fun findPlace() {
        val result = current() ?: return
        val kind = state.value.proposal?.kind?.lookup ?: return
        lookup(kind, result.input.session.revision)
    }

    fun clear() {
        mutableState.value = VehicleAdviceOutput()
    }

    fun canAnnounce(output: VehicleAdviceOutput): Boolean {
        val result = output.result ?: return false
        return output.phase == state.value.phase &&
            output.proposal == automaticAdvice.proposal &&
            (output.phase == VehicleAdvicePhase.READY || parked()) &&
            isCurrent(result)
    }

    private fun current(): GildongiVehicleAgentResult? = state.value.result?.takeIf {
        parked() && state.value.phase == VehicleAdvicePhase.READY && isCurrent(it)
    }

    private fun isCurrent(result: GildongiVehicleAgentResult): Boolean {
        val trip = snapshot()
        val time = now()
        if (!trip.collecting ||
            !adviceAllowed() ||
            trip.journey.phase != JourneyEntryPhase.ACTIVE ||
            result.input.session != GildongiJourneySession.from(trip) ||
            time.elapsedMillis - result.input.observedAt.elapsedMillis !in 0..30_000
        ) {
            return false
        }
        val latest = agent.recommend(result.input.copy(snapshot = trip, observedAt = time))
        return latest.proposals == result.proposals && latest.phase == result.phase
    }

    private val GildongiVehicleAgentResult.phase: VehicleAdvicePhase
        get() = when {
            proposals.isNotEmpty() -> VehicleAdvicePhase.READY
            availableEvidence.isEmpty() -> VehicleAdvicePhase.UNAVAILABLE
            else -> VehicleAdvicePhase.NO_PROPOSAL
        }
}
