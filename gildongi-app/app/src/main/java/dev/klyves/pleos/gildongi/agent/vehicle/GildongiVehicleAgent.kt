package dev.klyves.pleos.gildongi.agent.vehicle

import dev.klyves.pleos.gildongi.agent.commute.GildongiCommutePolicy
import dev.klyves.pleos.gildongi.agent.contract.GildongiVehicleAdvice
import dev.klyves.pleos.gildongi.agent.contract.GildongiVehicleAgentInput
import dev.klyves.pleos.gildongi.agent.contract.GildongiVehicleAgentResult
import dev.klyves.pleos.gildongi.agent.contract.PlaceRequest
import dev.klyves.pleos.gildongi.agent.contract.VehicleAdviceEvidence
import dev.klyves.pleos.gildongi.agent.contract.VehicleAdviceKind
import dev.klyves.pleos.gildongi.agent.travel.GildongiTravelPolicy
import dev.klyves.pleos.gildongi.context.model.LOCATION_MAX_AGE_MILLIS
import dev.klyves.pleos.gildongi.context.model.TripSignal
import dev.klyves.pleos.vehicle.SignalStatus
import dev.klyves.pleos.vehicle.VEHICLE_ADVICE_MAX_AGE_MILLIS
import dev.klyves.pleos.vehicle.VehicleFluidLevel
import dev.klyves.pleos.vehicle.VehicleSignal
import java.time.Instant
import java.time.ZoneId

/** Context + verified vehicle evidence -> bounded action proposals. Never diagnoses a driver. */
internal class GildongiVehicleAgent {
    val id = "vehicle"

    fun recommend(input: GildongiVehicleAgentInput): GildongiVehicleAgentResult {
        val trip = input.snapshot
        val now = input.observedAt.elapsedMillis
        val available = mutableSetOf<VehicleAdviceEvidence>()
        fun <T> read(signal: VehicleSignal<T>, evidence: VehicleAdviceEvidence): T? =
            signal.value?.takeIf {
                signal.status == SignalStatus.AVAILABLE &&
                    now - signal.updatedAtMillis in 0..VEHICLE_ADVICE_MAX_AGE_MILLIS
            }?.also { available += evidence }

        val vehicle = trip.vehicle
        val advice = vehicle.advice
        val driving = read(advice.drivingMinutes, VehicleAdviceEvidence.DRIVING_TIME)
            ?: (trip.observedDrivingMillis / 60_000).takeIf { it > 0 }?.let {
                available += VehicleAdviceEvidence.DRIVING_TIME
                it.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
            }
        val washer = read(advice.washerFluidLow, VehicleAdviceEvidence.WASHER)
        val oil = read(advice.engineOil, VehicleAdviceEvidence.ENGINE_OIL)
        val brake = read(advice.brakeFluid, VehicleAdviceEvidence.BRAKE_FLUID)
        val doors = read(advice.doorsOpen, VehicleAdviceEvidence.DOORS)
        val windows = read(advice.windowsOpen, VehicleAdviceEvidence.WINDOWS)
        val seats = read(advice.occupiedSeatAreas, VehicleAdviceEvidence.SEATS)
        val wipers = read(advice.wipersActive, VehicleAdviceEvidence.WIPERS)
        val cabin = read(advice.cabinCelsius, VehicleAdviceEvidence.CABIN)
        val battery = read(vehicle.batteryPercent, VehicleAdviceEvidence.BATTERY)?.takeIf {
            it in
                0..100
        }
        val fuel = read(vehicle.fuelPercent, VehicleAdviceEvidence.FUEL)?.takeIf { it in 0..100 }
        val range = read(vehicle.rangeMeters, VehicleAdviceEvidence.RANGE)?.takeIf {
            it.isFinite() &&
                it >= 0
        }
        val progress = trip.routeProgress?.takeIf {
            trip.navigation.guiding &&
                trip.navigation.status == SignalStatus.AVAILABLE &&
                trip.navigation.destination != null &&
                !trip.vehicleGps.blocksRouteDecisions &&
                trip.quality[TripSignal.ROUTE_PROGRESS] == SignalStatus.AVAILABLE &&
                now - it.receivedAtElapsedMillis in 0..LOCATION_MAX_AGE_MILLIS &&
                it.routeRevision == trip.navigation.routeRevision &&
                it.remainingMeters >= 0 &&
                it.remainingSeconds > 0
        }?.also { available += VehicleAdviceEvidence.ROUTE }
        val text = trip.journey.context?.situationText.orEmpty()
        val travel = GildongiTravelPolicy.matches(text)
        val commute = GildongiCommutePolicy.matches(text) && !travel
        val travelPlan = GildongiTravelPolicy.plan(text)
        val overnight = travel && PlaceRequest.LODGING in travelPlan.preferred
        val arriving = progress?.remainingSeconds?.let { it <= 600 } == true
        val proposals = mutableListOf<GildongiVehicleAdvice>()
        fun propose(kind: VehicleAdviceKind, vararg evidence: VehicleAdviceEvidence) {
            proposals += GildongiVehicleAdvice(kind, evidence.toSet())
        }
        if (brake != null && brake != VehicleFluidLevel.NORMAL) {
            propose(VehicleAdviceKind.BRAKE_INSPECTION, VehicleAdviceEvidence.BRAKE_FLUID)
        }
        if (oil != null && oil != VehicleFluidLevel.NORMAL) {
            propose(VehicleAdviceKind.OIL_INSPECTION, VehicleAdviceEvidence.ENGINE_OIL)
        }
        // Do not dilute a confirmed maintenance concern with leisure/extra-driving suggestions.
        if (proposals.isNotEmpty()) return GildongiVehicleAgentResult(input, proposals, available)
        if (doors == true) propose(VehicleAdviceKind.CLOSE_DOORS, VehicleAdviceEvidence.DOORS)
        if (washer == true) {
            propose(
                when {
                    wipers == true -> VehicleAdviceKind.WASHER_BEFORE_WIPING
                    commute -> VehicleAdviceKind.WASHER_BEFORE_COMMUTE
                    else -> VehicleAdviceKind.WASHER_BEFORE_TRAVEL
                },
                *if (wipers ==
                    true
                ) {
                    arrayOf(VehicleAdviceEvidence.WASHER, VehicleAdviceEvidence.WIPERS)
                } else {
                    arrayOf(VehicleAdviceEvidence.WASHER)
                },
            )
        }
        val margin = if (range != null &&
            progress != null
        ) {
            range - progress.remainingMeters
        } else {
            null
        }
        val energyConcern = margin?.let { it < 20_000 } == true ||
            battery?.let { it <= 20 } == true ||
            fuel?.let { it <= 20 } == true
        if (energyConcern) {
            val reasons = mutableSetOf<VehicleAdviceEvidence>()
            if (margin != null &&
                margin < 20_000
            ) {
                reasons +=
                    setOf(VehicleAdviceEvidence.RANGE, VehicleAdviceEvidence.ROUTE)
            }
            if (battery != null && battery <= 20) reasons += VehicleAdviceEvidence.BATTERY
            if (fuel != null && fuel <= 20) reasons += VehicleAdviceEvidence.FUEL
            proposals += GildongiVehicleAdvice(
                when {
                    margin != null && margin < 0 -> VehicleAdviceKind.ENERGY_ROUTE_SHORTFALL
                    commute -> VehicleAdviceKind.ENERGY_BEFORE_COMMUTE
                    travel -> VehicleAdviceKind.ENERGY_BEFORE_DETOUR
                    else -> VehicleAdviceKind.ENERGY_BEFORE_TRAVEL
                },
                reasons,
            )
        }
        if (windows == true && wipers == true) {
            propose(
                VehicleAdviceKind.CLOSE_WINDOWS,
                VehicleAdviceEvidence.WINDOWS,
                VehicleAdviceEvidence.WIPERS,
            )
        }
        if (cabin != null && cabin.isFinite()) {
            when {
                cabin >= 30 -> propose(VehicleAdviceKind.COOL_CABIN, VehicleAdviceEvidence.CABIN)
                cabin <= 10 -> propose(VehicleAdviceKind.WARM_CABIN, VehicleAdviceEvidence.CABIN)
            }
        }
        // Additional driving suggestions are withheld until the energy concern is addressed.
        if (!energyConcern &&
            doors != true &&
            !(windows == true && wipers == true) &&
            !(washer == true && wipers == true)
        ) {
            when {
                driving != null && driving >= 120 && arriving ->
                    propose(
                        VehicleAdviceKind.REST_AFTER_ARRIVAL,
                        VehicleAdviceEvidence.DRIVING_TIME,
                        VehicleAdviceEvidence.ROUTE,
                    )
                travel &&
                    PlaceRequest.LODGING in travelPlan.categories &&
                    !arriving &&
                    (driving ?: 0) >= 60 &&
                    (progress?.remainingSeconds ?: 0) >= 3_600 &&
                    isNight(input) ->
                    propose(
                        VehicleAdviceKind.NIGHT_REST,
                        VehicleAdviceEvidence.DRIVING_TIME,
                        VehicleAdviceEvidence.ROUTE,
                    )
                driving != null && driving >= 120 ->
                    propose(
                        VehicleAdviceKind.REST_BEFORE_CONTINUING,
                        VehicleAdviceEvidence.DRIVING_TIME,
                    )
                driving != null && driving >= 60 && (progress?.remainingSeconds ?: 0) >= 3_600 ->
                    propose(
                        VehicleAdviceKind.PLAN_LONG_TRIP_BREAK,
                        VehicleAdviceEvidence.DRIVING_TIME,
                        VehicleAdviceEvidence.ROUTE,
                    )
            }
            if (commute && arriving) {
                propose(VehicleAdviceKind.ARRIVAL_PARKING, VehicleAdviceEvidence.ROUTE)
            } else if (commute && progress == null) {
                // This is a request for missing context, never a company-address inference.
                propose(VehicleAdviceKind.COMMUTE_DESTINATION)
            }
            if (travel && overnight && arriving) {
                propose(VehicleAdviceKind.OVERNIGHT_STAY, VehicleAdviceEvidence.ROUTE)
            }
            if (travel && wipers == true) {
                propose(VehicleAdviceKind.INDOOR_BREAK, VehicleAdviceEvidence.WIPERS)
            } else if (travel && !overnight) {
                if ((seats ?: 0) >= 2) {
                    propose(VehicleAdviceKind.GROUP_BREAK, VehicleAdviceEvidence.SEATS)
                } else if (companionCue.containsMatchIn(text) && !soloCue.containsMatchIn(text)) {
                    propose(VehicleAdviceKind.GROUP_BREAK)
                }
            }
        }
        return GildongiVehicleAgentResult(
            input,
            proposals.distinctBy {
                it.kind
            }.take(4),
            available,
        )
    }

    private fun isNight(input: GildongiVehicleAgentInput): Boolean =
        Instant.ofEpochMilli(input.observedAt.utcMillis).atZone(ZoneId.of("Asia/Seoul")).hour.let {
            it >=
                22 ||
                it < 6
        }

    private companion object {
        val soloCue = Regex(
            "혼자|나\\s*홀로|\\b(?:alone|solo)\\b|(?:가족|친구|동료)\\s*없이",
            RegexOption.IGNORE_CASE,
        )
        val companionCue =
            Regex(
                "가족|친구|함께|아이와|아이랑|부모님|동료|with (?:friends|family|children)",
                RegexOption.IGNORE_CASE,
            )
    }
}
