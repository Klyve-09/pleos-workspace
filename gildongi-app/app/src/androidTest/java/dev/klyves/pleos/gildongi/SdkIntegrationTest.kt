package dev.klyves.pleos.gildongi

import android.os.Bundle
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.klyves.pleos.vehicle.SignalStatus
import dev.klyves.pleos.vehicle.VehicleMonitor
import dev.klyves.pleos.vehicle.VehicleSnapshot
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.BeforeClass
import org.junit.Test
import org.junit.runner.RunWith

// Pleos SDK의 차량 신호를 확인한다. 차량 입력과 서비스 준비는 외부 환경에 의존한다.
@RunWith(AndroidJUnit4::class)
class SdkIntegrationTest {
    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    private val context get() = instrumentation.targetContext

    // 검증: 실제 기본 차량 신호를 수신하고 같은 차속의 새 원본 관측도 다시 전달하는지 확인한다.
    // 범위: 콘솔 기대값 비교는 아래 별도 항목에서 수행한다. 호스트가 같은 차속을 계속 발행해야 한다.
    @Test
    fun vehicleSignalsAreAvailableAndRepeatedSpeedIsObserved() = verifyVehicleSignals()

    // 검증: gear/range/battery/speed 네 기대값과 실제 SDK 값을 모두 대조하고 잔량 AVAILABLE도 확인한다.
    // 범위: speed 단위는 m/s다. 기대값 인수가 전혀 없으면 이 콘솔 대조 항목은 건너뛴다.
    @Test
    fun vehicleSignalsMatchConsole() {
        val args = InstrumentationRegistry.getArguments()
        val keys = listOf("gear", "range", "battery", "speed")
        assumeTrue(
            "Console comparison requires explicit expected values",
            keys.any(args::containsKey),
        )
        assertTrue("Pass all console expectations: $keys", keys.all(args::containsKey))
        verifyVehicleSignals(
            ExpectedVehicle(
                requireNotNull(args.getString("gear")),
                requireNotNull(args.getString("range")).toFloat(),
                requireNotNull(args.getString("battery")).toInt(),
                requireNotNull(args.getString("speed")).toFloat(),
            ),
        )
    }

    private data class ExpectedVehicle(
        val gear: String,
        val range: Float,
        val battery: Int,
        val speed: Float,
    )

    private fun verifyVehicleSignals(expected: ExpectedVehicle? = null) {
        val values = LinkedBlockingQueue<VehicleSnapshot>()
        val observations = LinkedBlockingQueue<VehicleSnapshot>()
        lateinit var monitor: VehicleMonitor
        instrumentation.runOnMainSync {
            monitor = VehicleMonitor(context, { observations.offer(it) }) { values.offer(it) }
            monitor.start()
        }
        try {
            val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(15)
            var matched = false
            var last = VehicleSnapshot()
            while (!matched && System.nanoTime() < deadline) {
                last = values.poll(1, TimeUnit.SECONDS) ?: continue
                val actualSpeed = last.speedMetersPerSecond.value ?: 999f
                matched = last.gear.status == SignalStatus.AVAILABLE &&
                    last.speedMetersPerSecond.status == SignalStatus.AVAILABLE &&
                    last.rangeMeters.status == SignalStatus.AVAILABLE &&
                    last.uxRestrictions.status == SignalStatus.AVAILABLE &&
                    (
                        expected == null ||
                            (
                                last.gear.value?.name == expected.gear &&
                                    kotlin.math.abs(actualSpeed - expected.speed) < 0.1f &&
                                    last.rangeMeters.value == expected.range &&
                                    last.batteryPercent.status == SignalStatus.AVAILABLE &&
                                    last.batteryPercent.value == expected.battery
                                )
                        )
            }
            assertTrue("Expected real console signals; last snapshot: $last", matched)
            val firstSpeed = last.speedMetersPerSecond
            val repeatDeadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5)
            var repeatedSpeed = firstSpeed
            while (System.nanoTime() < repeatDeadline) {
                val next = observations.poll(500, TimeUnit.MILLISECONDS)?.speedMetersPerSecond
                    ?: continue
                if (next.status == SignalStatus.AVAILABLE &&
                    next.value == firstSpeed.value &&
                    next.updatedAtMillis > firstSpeed.updatedAtMillis &&
                    next.sourceElapsedNanos != firstSpeed.sourceElapsedNanos
                ) {
                    repeatedSpeed = next
                    break
                }
            }
            assertTrue(
                "Expected a newer observation of the same AAOS speed",
                repeatedSpeed != firstSpeed,
            )
            instrumentation.sendStatus(
                0,
                Bundle().apply {
                    putString("vehicleSnapshot", last.toString())
                    putLong(
                        "sameSpeedReceiveDeltaMillis",
                        repeatedSpeed.updatedAtMillis - firstSpeed.updatedAtMillis,
                    )
                },
            )
        } finally {
            instrumentation.runOnMainSync { monitor.close() }
        }
    }

    companion object {
        @JvmStatic
        @BeforeClass
        fun allowVehicleTestData() {
            val instrumentation = InstrumentationRegistry.getInstrumentation()
            for (permission in listOf(
                "android.car.permission.CAR_SPEED",
                "android.car.permission.CAR_ENERGY",
            )) {
                instrumentation.uiAutomation.grantRuntimePermission(
                    instrumentation.targetContext.packageName,
                    permission,
                )
            }
        }
    }
}
