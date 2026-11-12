package dev.klyves.pleos.gildongi.output.policy

import dev.klyves.pleos.vehicle.SignalStatus
import dev.klyves.pleos.vehicle.VehicleGear
import dev.klyves.pleos.vehicle.VehicleSignal
import dev.klyves.pleos.vehicle.VehicleSnapshot
import dev.klyves.pleos.vehicle.VehicleUxRestrictions
import org.junit.Assert.assertEquals
import org.junit.Test

class VehiclePresentationTest {
    private val now = 10_000L
    private val parked = VehicleSnapshot(
        speedMetersPerSecond = VehicleSignal.received(0f, now),
        gear = VehicleSignal.received(VehicleGear.PARK, now),
        uxRestrictions = VehicleSignal.received(VehicleUxRestrictions(false, 0), now),
    )

    @Test
    fun onlyConfirmedParkingWithoutPlatformRestrictionsAllowsCards() {
        assertEquals(VehiclePresentation.PARKED, vehiclePresentation(parked, now))
        assertEquals(
            VehiclePresentation.RESTRICTED,
            vehiclePresentation(
                parked.copy(
                    uxRestrictions = VehicleSignal.received(VehicleUxRestrictions(true, 80), now),
                ),
                now,
            ),
        )
        assertEquals(VehiclePresentation.UNKNOWN, vehiclePresentation(VehicleSnapshot(), now))
    }

    @Test
    fun forwardAndReverseMotionCloseCardsEvenIfGearStillSaysPark() {
        for (speed in listOf(11.11f, -2f, 0.001f)) {
            assertEquals(
                VehiclePresentation.MOVING,
                vehiclePresentation(
                    parked.copy(speedMetersPerSecond = VehicleSignal.received(speed, now)),
                    now,
                ),
            )
        }
    }

    @Test
    fun driveAtZeroAndReverseAtZeroNeverEnableFullCards() {
        assertEquals(
            VehiclePresentation.SIGNAL_WAIT,
            vehiclePresentation(
                parked.copy(gear = VehicleSignal.received(VehicleGear.DRIVE, now)),
                now,
            ),
        )
        assertEquals(
            VehiclePresentation.RESTRICTED,
            vehiclePresentation(
                parked.copy(gear = VehicleSignal.received(VehicleGear.REVERSE, now)),
                now,
            ),
        )
    }

    @Test
    fun staleInvalidAndPermissionDeniedSpeedNeverBecomeParking() {
        assertEquals(VehiclePresentation.UNKNOWN, vehiclePresentation(parked, now + 3_001))
        for (signal in listOf(
            VehicleSignal<Float>(status = SignalStatus.PERMISSION_REQUIRED),
            VehicleSignal<Float>(status = SignalStatus.ERROR),
            VehicleSignal.received(Float.NaN, now),
        )) {
            assertEquals(
                VehiclePresentation.UNKNOWN,
                vehiclePresentation(parked.copy(speedMetersPerSecond = signal), now),
            )
        }
    }
}
