package dev.klyves.pleos.vehicle

enum class SignalStatus {
    WAITING,
    AVAILABLE,
    STALE,
    UNAVAILABLE,
    PERMISSION_REQUIRED,
    UNSUPPORTED,
    ERROR,
}
data class VehicleSignal<T>(
    val value: T? = null,
    val status: SignalStatus = SignalStatus.WAITING,
    val updatedAtMillis: Long = 0,
    val sourceElapsedNanos: Long? = null,
) {
    companion object {
        fun <T> received(value: T?, now: Long, sourceElapsedNanos: Long? = null): VehicleSignal<T> = VehicleSignal(
            value,
            if (value == null) SignalStatus.UNAVAILABLE else SignalStatus.AVAILABLE,
            now,
        sourceElapsedNanos,
        )
    }
}
enum class VehicleGear {
    PARK,
    DRIVE,
    REVERSE,
    NEUTRAL,
    OTHER,
}
data class VehicleUxRestrictions(val requiresOptimization: Boolean, val activeRestrictions: Int)
data class VehicleSnapshot(
    val speedMetersPerSecond: VehicleSignal<Float> = VehicleSignal(),
    val gear: VehicleSignal<VehicleGear> = VehicleSignal(),
    val rangeMeters: VehicleSignal<Float> = VehicleSignal(),
    val batteryPercent: VehicleSignal<Int> = VehicleSignal(),
    val fuelPercent: VehicleSignal<Int> = VehicleSignal(),
    val uxRestrictions: VehicleSignal<VehicleUxRestrictions> = VehicleSignal(),
    val advice: VehicleAdviceSnapshot = VehicleAdviceSnapshot(),
)

const val VEHICLE_SPEED_MAX_AGE_MILLIS = 3_000L
