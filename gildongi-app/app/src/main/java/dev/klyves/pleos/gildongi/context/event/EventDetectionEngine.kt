package dev.klyves.pleos.gildongi.context.event

import dev.klyves.pleos.gildongi.context.journey.JourneyActivation
import dev.klyves.pleos.gildongi.context.model.GuidanceEnd
import dev.klyves.pleos.gildongi.context.model.TripMotion
import dev.klyves.pleos.gildongi.context.model.TripSignal
import dev.klyves.pleos.gildongi.context.model.TripSnapshot
import dev.klyves.pleos.gildongi.context.model.VehicleGpsMismatch
import dev.klyves.pleos.vehicle.SignalStatus

internal sealed interface TripChange {
    data class JourneyActivated(val activation: JourneyActivation) : TripChange
    data class MotionChanged(val from: TripMotion, val to: TripMotion) : TripChange
    data class AvailabilityChanged(
        val signal: TripSignal,
        val from: SignalStatus,
        val to: SignalStatus,
    ) : TripChange
    data class ParkSpeedConflictChanged(val active: Boolean) : TripChange
    data class VehicleGpsConflictChanged(
        val from: VehicleGpsMismatch?,
        val to: VehicleGpsMismatch?,
    ) : TripChange
    data class EtaChanged(val deltaSeconds: Long, val estimatedArrivalUtcMillis: Long) : TripChange
    data class EnergyReserveChanged(val low: Boolean, val marginMeters: Double) : TripChange
    data object RouteChanged : TripChange
    data object GuidanceStarted : TripChange
    data class GuidanceEnded(val reason: GuidanceEnd) : TripChange
}

internal data class TripEvent(
    val sequence: Long,
    val session: Long,
    val stateRevision: Long,
    val journeyId: String?,
    val entryRevision: Long,
    val routeRevision: Long?,
    val elapsedMillis: Long,
    val change: TripChange,
)

internal object EventDetectionEngine {
    fun changes(
        before: TripSnapshot,
        after: TripSnapshot,
        parkSpeedConflictChanged: Boolean?,
    ): List<TripChange> = buildList {
        if (after.journey.context != before.journey.context) {
            after.journey.activation?.let { add(TripChange.JourneyActivated(it)) }
        }
        if (!after.collecting) return@buildList
        for ((signal, to) in after.quality) {
            val from = before.quality[signal] ?: SignalStatus.WAITING
            if (from != to) add(TripChange.AvailabilityChanged(signal, from, to))
        }
        if (before.motion != TripMotion.UNKNOWN &&
            after.motion != TripMotion.UNKNOWN &&
            before.motion != after.motion
        ) {
            add(TripChange.MotionChanged(before.motion, after.motion))
        }
        parkSpeedConflictChanged?.let { add(TripChange.ParkSpeedConflictChanged(it)) }
        if (before.vehicleGps.confirmedMismatch != after.vehicleGps.confirmedMismatch) {
            add(
                TripChange.VehicleGpsConflictChanged(
                    before.vehicleGps.confirmedMismatch,
                    after.vehicleGps.confirmedMismatch,
                ),
            )
        }
        val previousRoute = before.navigation
        val currentRoute = after.navigation
        if (currentRoute.routeRevision != null &&
            previousRoute.routeRevision != currentRoute.routeRevision
        ) {
            add(TripChange.RouteChanged)
        }
        if (!previousRoute.guiding && currentRoute.guiding) add(TripChange.GuidanceStarted)
        if (previousRoute.guiding && !currentRoute.guiding && currentRoute.guidanceEnd != null) {
            add(TripChange.GuidanceEnded(currentRoute.guidanceEnd))
        }
    }
}
