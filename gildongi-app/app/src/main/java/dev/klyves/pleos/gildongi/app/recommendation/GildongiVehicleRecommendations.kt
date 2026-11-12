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

/** Executes explicit requests and invalidates output; context interpretation belongs to the Agent. */
internal class GildongiVehicleRecommendations(
    private val agent: GildongiVehicleAgent,
    private val snapshot: () -> TripSnapshot,
    private val now: () -> TripTime,
    private val parked: () -> Boolean,
    private val speechAllowed: () -> Boolean,
    private val speak: (VehicleAdviceOutput, () -> Boolean) -> Unit,
    private val lookup: (PlaceRequest, Long) -> Unit,
) : GildongiVehicleRecommendationUi {
    private val mutableState = MutableStateFlow(VehicleAdviceOutput())
    override val state = mutableState.asStateFlow()

    override fun request() {
        if (!parked()) return
        val trip = snapshot()
        val session = GildongiJourneySession.from(trip)
        if (session == null || trip.journey.phase != JourneyEntryPhase.ACTIVE) {
            mutableState.value = VehicleAdviceOutput(VehicleAdvicePhase.NEEDS_CONTEXT)
            return
        }
        val result = agent.recommend(GildongiVehicleAgentInput(session, trip, now()))
        val phase = when {
            result.proposals.isNotEmpty() -> VehicleAdvicePhase.READY
            result.availableEvidence.isEmpty() -> VehicleAdvicePhase.UNAVAILABLE
            else -> VehicleAdvicePhase.NO_PROPOSAL
        }
        mutableState.value = VehicleAdviceOutput(phase, result, canRead = speechAllowed())
    }

    fun onTripUpdated() {
        val result = state.value.result ?: return
        if (!isCurrent(result)) {
            mutableState.value = VehicleAdviceOutput(VehicleAdvicePhase.CHANGED)
        } else if (state.value.canRead != speechAllowed()) {
            mutableState.value = state.value.copy(canRead = speechAllowed())
        }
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

    private fun current(): GildongiVehicleAgentResult? = state.value.result?.takeIf {
        state.value.phase == VehicleAdvicePhase.READY && isCurrent(it)
    }

    private fun isCurrent(result: GildongiVehicleAgentResult): Boolean {
        val trip = snapshot()
        val time = now()
        if (!parked() ||
            result.input.session != GildongiJourneySession.from(trip) ||
            time.elapsedMillis - result.input.observedAt.elapsedMillis !in 0..30_000
        ) {
            return false
        }
        val latest = agent.recommend(result.input.copy(snapshot = trip, observedAt = time))
        return latest.proposals == result.proposals
    }
}
