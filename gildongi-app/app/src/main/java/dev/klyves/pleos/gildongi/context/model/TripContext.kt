package dev.klyves.pleos.gildongi.context.model

import dev.klyves.pleos.gildongi.context.journey.JourneyActivation
import dev.klyves.pleos.gildongi.context.journey.JourneyContext
import dev.klyves.pleos.gildongi.context.journey.JourneyEntryPhase
import dev.klyves.pleos.gildongi.context.journey.JourneyEntryState
import dev.klyves.pleos.vehicle.SignalStatus
import dev.klyves.pleos.vehicle.VehicleSnapshot

internal data class TripTime(val elapsedMillis: Long, val utcMillis: Long)

internal data class TripJourney(
    val phase: JourneyEntryPhase,
    val id: String?,
    val context: JourneyContext?,
    val revision: Long,
    val activation: JourneyActivation?,
) {
    companion object {
        fun from(entry: JourneyEntryState) = TripJourney(
            entry.phase,
            entry.record?.takeIf { !it.ended }?.id,
            entry.active,
            entry.revision,
            entry.activation,
        )
    }
}

internal data class TripFix(
    val latitude: Double,
    val longitude: Double,
    val altitude: Double,
    val heading: Float,
    val confidence: Float,
    val sourceUtcMillis: Long,
    val receivedAtElapsedMillis: Long,
) {
    fun isFresh(now: TripTime): Boolean = latitude in -90.0..90.0 &&
        longitude in -180.0..180.0 &&
        sourceUtcMillis > 0 &&
        now.utcMillis - sourceUtcMillis in -5_000..LOCATION_MAX_AGE_MILLIS &&
        now.elapsedMillis - receivedAtElapsedMillis in 0..LOCATION_MAX_AGE_MILLIS
}

internal const val LOCATION_MAX_AGE_MILLIS = 15_000L

internal data class TripLocation(
    val status: SignalStatus = SignalStatus.WAITING,
    val wgs84: TripFix? = null,
)

internal data class TripDestination(val name: String, val latitude: Double, val longitude: Double)

internal data class TripMatchedPosition(
    val katecX: Double,
    val katecY: Double,
    val sourceUtcMillis: Long?,
    val receivedAtElapsedMillis: Long,
    val road: String?,
)

internal data class TripRouteProgress(
    val routeRevision: Long,
    val remainingMeters: Int,
    val remainingSeconds: Int,
    val calculatedAtUtcMillis: Long,
    val receivedAtElapsedMillis: Long,
) {
    val estimatedArrivalUtcMillis: Long get() = calculatedAtUtcMillis + remainingSeconds * 1_000L
}

internal enum class GuidanceEnd {
    USER_REQUEST,
    DESTINATION_REPLACED,
    JOURNEY_CHANGED,
    FOREGROUND_STOP,
    ERROR,
    UNKNOWN,
}

internal data class TripNavigation(
    val status: SignalStatus = SignalStatus.WAITING,
    val routeRevision: Long? = null,
    val routeUpdatedAtElapsedMillis: Long? = null,
    val destination: TripDestination? = null,
    val guiding: Boolean = false,
    val guidanceEnd: GuidanceEnd? = null,
    val progress: TripRouteProgress? = null,
    val matched: TripMatchedPosition? = null,
)

internal enum class TripSource {
    AAOS_PROPERTY,
    AAOS_UX,
    PLEOS_VEHICLE,
    PLEOS_LOCATION,
    KAKAO_NAVIGATION,
}

internal enum class TripSignal(val source: TripSource) {
    SPEED(TripSource.AAOS_PROPERTY),
    GEAR(TripSource.AAOS_PROPERTY),
    RANGE(TripSource.AAOS_PROPERTY),
    UX_RESTRICTIONS(TripSource.AAOS_UX),
    BATTERY(TripSource.PLEOS_VEHICLE),
    FUEL(TripSource.PLEOS_VEHICLE),
    LOCATION(TripSource.PLEOS_LOCATION),
    NAVIGATION(TripSource.KAKAO_NAVIGATION),
    ROUTE_PROGRESS(TripSource.KAKAO_NAVIGATION),
}

internal enum class TripMotion { UNKNOWN, PARKED, SIGNAL_WAIT, MOVING, OTHER_STOPPED }
internal enum class TripConflict { UNKNOWN, CLEAR, PENDING, ACTIVE }

internal enum class VehicleGpsMismatch { GPS_MOVING_WHILE_STOPPED, GPS_STILL_WHILE_MOVING }

internal data class VehicleGpsComparison(
    val status: TripConflict = TripConflict.UNKNOWN,
    val observedMismatch: VehicleGpsMismatch? = null,
    val confirmedMismatch: VehicleGpsMismatch? = null,
    val gpsMetersPerSecond: Double? = null,
) {
    val blocksRouteDecisions: Boolean
        get() = status == TripConflict.PENDING || confirmedMismatch != null
}

internal enum class EtaChangeStatus { HELD, MONITORING, CHANGE_PENDING }
internal enum class EnergyReserveStatus { HELD, SUFFICIENT, LOW_PENDING, LOW, RECOVERY_PENDING }

internal data class TripSnapshot(
    val journey: TripJourney,
    val session: Long = 0,
    val revision: Long = 0,
    val collecting: Boolean = false,
    val vehicle: VehicleSnapshot = VehicleSnapshot(),
    val location: TripLocation = TripLocation(),
    val navigation: TripNavigation = TripNavigation(),
    val quality: Map<TripSignal, SignalStatus> = emptyMap(),
    val parkSpeedConflict: TripConflict = TripConflict.UNKNOWN,
    val vehicleGps: VehicleGpsComparison = VehicleGpsComparison(),
    val etaChangeStatus: EtaChangeStatus = EtaChangeStatus.HELD,
    val energyReserveStatus: EnergyReserveStatus = EnergyReserveStatus.HELD,
    val motion: TripMotion = TripMotion.UNKNOWN,
    val observedDrivingMillis: Long = 0,
) {
    val routeProgress: TripRouteProgress?
        get() = navigation.progress.takeIf {
            quality[TripSignal.ROUTE_PROGRESS] == SignalStatus.AVAILABLE
        }

    val rangeMarginMeters: Double?
        get() = routeProgress?.let { progress ->
            vehicle.rangeMeters.value
                ?.takeIf { quality[TripSignal.RANGE] == SignalStatus.AVAILABLE }
                ?.toDouble()?.minus(progress.remainingMeters)
        }
}

internal sealed interface TripInput {
    data class Entry(val value: TripJourney) : TripInput
    data class Vehicle(val value: VehicleSnapshot) : TripInput
    data class Location(val value: TripLocation) : TripInput
    data class Navigation(val value: TripNavigation) : TripInput
    data object Tick : TripInput
}
