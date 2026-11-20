package dev.klyves.pleos.gildongi.output.policy

import dev.klyves.pleos.vehicle.SignalStatus
import dev.klyves.pleos.vehicle.VehicleGear
import dev.klyves.pleos.vehicle.VehicleSignal
import dev.klyves.pleos.vehicle.VehicleSnapshot
import dev.klyves.pleos.vehicle.VehicleUxRestrictions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 범위: 직접 만든 VehicleSnapshot으로 화면 제한과 권한창 표시 조건을 확인한다.
class VehiclePresentationTest {
    private val now = 10_000L
    private val parked = VehicleSnapshot(
        speedMetersPerSecond = VehicleSignal.received(0f, now),
        gear = VehicleSignal.received(VehicleGear.PARK, now),
        uxRestrictions = VehicleSignal.received(VehicleUxRestrictions(false, 0), now),
    )

    @Test
    fun drivingAndSignalWaitAllowVoiceAdviceWithoutUnlockingCards() {
        assertTrue(vehicleAdviceAllowed(parked, now))
        for (speed in listOf(0f, 11.11f)) {
            val driving = parked.copy(
                gear = VehicleSignal.received(VehicleGear.DRIVE, now),
                speedMetersPerSecond = VehicleSignal.received(speed, now),
                uxRestrictions = VehicleSignal.received(VehicleUxRestrictions(true, 80), now),
            )
            assertTrue(vehicleAdviceAllowed(driving, now))
            assertEquals(
                if (speed == 0f) VehiclePresentation.SIGNAL_WAIT else VehiclePresentation.MOVING,
                vehiclePresentation(driving, now),
            )
            assertFalse(vehicleAdviceAllowed(driving, now + 3_001))
        }
    }

    @Test
    fun reverseAndConflictingOrUnknownSignalsDoNotAllowAdvice() {
        for (gear in VehicleGear.entries) {
            for (speed in listOf(-2f, 0f, 11.11f, Float.NaN)) {
                val vehicle = parked.copy(
                    gear = VehicleSignal.received(gear, now),
                    speedMetersPerSecond = VehicleSignal.received(speed, now),
                )
                assertEquals(
                    "$gear at $speed",
                    (gear == VehicleGear.PARK && speed == 0f) ||
                        (gear == VehicleGear.DRIVE && speed >= 0f),
                    vehicleAdviceAllowed(vehicle, now),
                )
            }
        }
        assertFalse(vehicleAdviceAllowed(VehicleSnapshot(), now))
        for (status in SignalStatus.entries.filter { it != SignalStatus.AVAILABLE }) {
            assertFalse(
                vehicleAdviceAllowed(parked.copy(gear = VehicleSignal(status = status)), now),
            )
            assertFalse(
                vehicleAdviceAllowed(
                    parked.copy(uxRestrictions = VehicleSignal(status = status)),
                    now,
                ),
            )
        }
    }

    // 검증: P·0·UX 제한 없음은 PARKED, 플랫폼 제한은 RESTRICTED, 신호 없는 기본 상태는 UNKNOWN으로 분류한다.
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

    // 검증: 기어가 P여도 양수·음수·미세한 비영 차속은 모두 MOVING으로 분류한다.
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

    // 검증: 0 차속에서 D는 신호 대기, R은 제한 상태로 분류하여 PARKED를 반환하지 않는다.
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

    // 검증: 3,001ms 지난 차속과 권한 필요·오류·NaN 차속은 UNKNOWN으로 분류한다.
    // 범위: 기어·UX 제한의 누락, 미래 차속과 정확히 3,000ms인 경계는 이 항목에서 검사하지 않는다.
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

    @Test
    fun missingSpeedPermissionAllowsThePromptInUnrestrictedPark() {
        val missingSpeed = parked.copy(
            speedMetersPerSecond = VehicleSignal(status = SignalStatus.PERMISSION_REQUIRED),
        )
        assertTrue(startupPermissionPromptAllowed(missingSpeed, now))
        assertEquals(VehiclePresentation.UNKNOWN, vehiclePresentation(missingSpeed, now))
        for (gear in VehicleGear.entries.filter { it != VehicleGear.PARK }) {
            assertFalse(
                startupPermissionPromptAllowed(
                    missingSpeed.copy(gear = VehicleSignal.received(gear, now)),
                    now,
                ),
            )
        }
        assertFalse(startupPermissionPromptAllowed(missingSpeed.copy(gear = VehicleSignal()), now))
        assertFalse(
            startupPermissionPromptAllowed(
                missingSpeed.copy(uxRestrictions = VehicleSignal()),
                now,
            ),
        )
        for (restrictions in listOf(
            VehicleUxRestrictions(true, 0),
            VehicleUxRestrictions(false, 80),
        )) {
            assertFalse(
                startupPermissionPromptAllowed(
                    missingSpeed.copy(uxRestrictions = VehicleSignal.received(restrictions, now)),
                    now,
                ),
            )
        }
    }

    @Test
    fun availableSpeedMustBeFreshAndZeroToShowThePermissionPrompt() {
        assertTrue(startupPermissionPromptAllowed(parked, now))
        assertFalse(startupPermissionPromptAllowed(parked, now + 3_001))
        for (speed in listOf(0.1f, -2f)) {
            assertFalse(
                startupPermissionPromptAllowed(
                    parked.copy(speedMetersPerSecond = VehicleSignal.received(speed, now)),
                    now,
                ),
            )
        }
    }
}
