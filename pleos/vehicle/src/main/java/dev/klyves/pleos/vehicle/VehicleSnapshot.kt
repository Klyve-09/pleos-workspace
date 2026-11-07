package dev.klyves.pleos.vehicle

enum class SignalStatus {
    WAITING,
    AVAILABLE,
    UNAVAILABLE,
    PERMISSION_REQUIRED,
    UNSUPPORTED,
    ERROR,
}
data class VehicleSignal<T>(val value: T? = null, val status: SignalStatus = SignalStatus.WAITING, val updatedAtMillis: Long = 0) {
    companion object {
        fun <T> received(value: T?, now: Long): VehicleSignal<T> = VehicleSignal(
            value,
            if (value == null) SignalStatus.UNAVAILABLE else SignalStatus.AVAILABLE,
            now,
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
)
