package dev.klyves.pleos.gildongi.output.policy

import dev.klyves.pleos.vehicle.SignalStatus
import dev.klyves.pleos.vehicle.VEHICLE_SPEED_MAX_AGE_MILLIS
import dev.klyves.pleos.vehicle.VehicleGear
import dev.klyves.pleos.vehicle.VehicleSnapshot

enum class VehiclePresentation { UNKNOWN, PARKED, SIGNAL_WAIT, MOVING, RESTRICTED }

/** App policy only narrows the platform's restrictions. Unknown data never enables cards. */
fun vehiclePresentation(vehicle: VehicleSnapshot, nowMillis: Long): VehiclePresentation {
    val speed = vehicle.speedMetersPerSecond
    val gear = vehicle.gear
    val ux = vehicle.uxRestrictions
    if (speed.status != SignalStatus.AVAILABLE ||
        gear.status != SignalStatus.AVAILABLE ||
        ux.status != SignalStatus.AVAILABLE ||
        nowMillis - speed.updatedAtMillis !in 0..VEHICLE_SPEED_MAX_AGE_MILLIS
    ) {
        return VehiclePresentation.UNKNOWN
    }
    val metersPerSecond = speed.value ?: return VehiclePresentation.UNKNOWN
    if (!metersPerSecond.isFinite()) return VehiclePresentation.UNKNOWN
    if (metersPerSecond != 0f) return VehiclePresentation.MOVING
    if (gear.value == VehicleGear.DRIVE) return VehiclePresentation.SIGNAL_WAIT
    val restrictions = ux.value ?: return VehiclePresentation.UNKNOWN
    return if (gear.value == VehicleGear.PARK &&
        !restrictions.requiresOptimization &&
        restrictions.activeRestrictions == 0
    ) {
        VehiclePresentation.PARKED
    } else {
        VehiclePresentation.RESTRICTED
    }
}

/** Voice-only advice can continue in Drive; this never enables a screen or navigation action. */
internal fun vehicleAdviceAllowed(vehicle: VehicleSnapshot, nowMillis: Long): Boolean =
    when (vehiclePresentation(vehicle, nowMillis)) {
        VehiclePresentation.PARKED -> true
        VehiclePresentation.MOVING, VehiclePresentation.SIGNAL_WAIT ->
            vehicle.gear.value == VehicleGear.DRIVE &&
                (vehicle.speedMetersPerSecond.value ?: -1f) >= 0f
        else -> false
    }
