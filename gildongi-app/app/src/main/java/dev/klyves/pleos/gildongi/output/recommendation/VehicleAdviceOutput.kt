package dev.klyves.pleos.gildongi.output.recommendation

import dev.klyves.pleos.gildongi.agent.contract.GildongiVehicleAgentResult

internal enum class VehicleAdvicePhase {
    IDLE,
    CONFIRMING_PREVIOUS,
    NEEDS_CONTEXT,
    UNAVAILABLE,
    NO_PROPOSAL,
    READY,
}

internal data class VehicleAdviceOutput(
    val phase: VehicleAdvicePhase = VehicleAdvicePhase.IDLE,
    val result: GildongiVehicleAgentResult? = null,
    val index: Int = 0,
    val canRead: Boolean = false,
) {
    val proposal get() = result?.proposals?.getOrNull(index)
}
