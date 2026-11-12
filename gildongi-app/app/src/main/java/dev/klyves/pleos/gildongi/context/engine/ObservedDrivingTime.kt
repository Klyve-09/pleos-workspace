package dev.klyves.pleos.gildongi.context.engine

import dev.klyves.pleos.vehicle.SignalStatus
import dev.klyves.pleos.vehicle.VEHICLE_SPEED_MAX_AGE_MILLIS
import dev.klyves.pleos.vehicle.VehicleSignal

/** Counts only intervals bounded by fresh, moving observations. Gaps are never extrapolated. */
internal class ObservedDrivingTime {
    private var previousAt: Long? = null
    private var previousMoving = false
    var millis = 0L
        private set

    fun observe(speed: VehicleSignal<Float>, now: Long) {
        val moving = speed.status == SignalStatus.AVAILABLE &&
            speed.value?.let { it.isFinite() && it != 0f } == true &&
            now - speed.updatedAtMillis in 0..VEHICLE_SPEED_MAX_AGE_MILLIS
        if (speed.updatedAtMillis == previousAt) {
            if (!moving) previousMoving = false
            return
        }
        val gap = previousAt?.let { speed.updatedAtMillis - it }
        if (previousMoving && moving && gap != null && gap in 1..VEHICLE_SPEED_MAX_AGE_MILLIS) {
            millis += gap
        }
        previousAt = speed.updatedAtMillis
        previousMoving = moving
    }
}
