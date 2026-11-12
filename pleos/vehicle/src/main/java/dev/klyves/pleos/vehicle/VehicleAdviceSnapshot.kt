package dev.klyves.pleos.vehicle

/** Read-only observations, without app-specific thresholds or recommendation decisions. */
data class VehicleAdviceSnapshot(
    val drivingMinutes: VehicleSignal<Int> = VehicleSignal(),
    val washerFluidLow: VehicleSignal<Boolean> = VehicleSignal(),
    val engineOil: VehicleSignal<VehicleFluidLevel> = VehicleSignal(),
    val brakeFluid: VehicleSignal<VehicleFluidLevel> = VehicleSignal(),
    val doorsOpen: VehicleSignal<Boolean> = VehicleSignal(),
    val windowsOpen: VehicleSignal<Boolean> = VehicleSignal(),
    val occupiedSeatAreas: VehicleSignal<Int> = VehicleSignal(),
    val wipersActive: VehicleSignal<Boolean> = VehicleSignal(),
    val cabinCelsius: VehicleSignal<Float> = VehicleSignal(),
) {
    val signals: List<VehicleSignal<*>> get() = listOf(
        drivingMinutes, washerFluidLow, engineOil, brakeFluid, doorsOpen, windowsOpen,
        occupiedSeatAreas, wipersActive, cabinCelsius,
    )
}

enum class VehicleFluidLevel { NORMAL, LOW, HIGH, CRITICALLY_LOW }

/** Samples are polled every ten seconds; an unanswered/late sample is never current evidence. */
const val VEHICLE_ADVICE_MAX_AGE_MILLIS = 25_000L
