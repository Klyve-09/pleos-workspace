package dev.klyves.pleos.gildongi.agent.contract

import dev.klyves.pleos.gildongi.context.model.TripSnapshot
import dev.klyves.pleos.gildongi.context.model.TripTime

/** An action proposal, not a POI. No invented place or automatic vehicle/navigation command. */
internal data class GildongiVehicleAgentInput(
    val session: GildongiJourneySession,
    val snapshot: TripSnapshot,
    val observedAt: TripTime,
)

internal enum class VehicleAdviceKind(val lookup: PlaceRequest? = null) {
    BRAKE_INSPECTION,
    OIL_INSPECTION,
    CLOSE_DOORS,
    WASHER_BEFORE_WIPING,
    WASHER_BEFORE_TRAVEL,
    WASHER_BEFORE_COMMUTE,
    ENERGY_ROUTE_SHORTFALL,
    ENERGY_BEFORE_DETOUR,
    ENERGY_BEFORE_COMMUTE,
    ENERGY_BEFORE_TRAVEL,
    REST_AFTER_ARRIVAL,
    REST_BEFORE_CONTINUING(PlaceRequest.CAFE),
    PLAN_LONG_TRIP_BREAK(PlaceRequest.CAFE),
    NIGHT_REST(PlaceRequest.LODGING),
    CLOSE_WINDOWS,
    COOL_CABIN,
    WARM_CABIN,
    INDOOR_BREAK(PlaceRequest.CAFE),
    COMMUTE_DESTINATION,
    ARRIVAL_PARKING(PlaceRequest.PARKING),
    OVERNIGHT_STAY(PlaceRequest.LODGING),
    GROUP_BREAK(PlaceRequest.CAFE),
}

internal enum class VehicleAdviceEvidence {
    DRIVING_TIME,
    WASHER,
    ENGINE_OIL,
    BRAKE_FLUID,
    DOORS,
    WINDOWS,
    SEATS,
    WIPERS,
    CABIN,
    BATTERY,
    FUEL,
    RANGE,
    ROUTE,
}

internal data class GildongiVehicleAdvice(
    val kind: VehicleAdviceKind,
    val evidence: Set<VehicleAdviceEvidence>,
)

internal data class GildongiVehicleAgentResult(
    val input: GildongiVehicleAgentInput,
    val proposals: List<GildongiVehicleAdvice>,
    val availableEvidence: Set<VehicleAdviceEvidence>,
)
