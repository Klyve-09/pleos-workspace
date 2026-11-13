package dev.klyves.pleos.gildongi

import android.os.Bundle
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.klyves.pleos.tts.PlaybackPhase
import dev.klyves.pleos.tts.PleosSpeechPlayer
import dev.klyves.pleos.vehicle.SignalStatus
import dev.klyves.pleos.vehicle.VehicleMonitor
import dev.klyves.pleos.vehicle.VehicleSnapshot
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.BeforeClass
import org.junit.Test
import org.junit.runner.RunWith

// 범위: 실제 Pleos 차량·TTS 서비스를 사용하는 계측이다. 차량 입력과 서비스 준비는 외부 환경에 의존한다.
// 권한을 미리 부여하므로 최초 실행의 권한 요청·거부 흐름이나 실차 동작을 검증하는 시험은 아니다.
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

    // 검증: 실제 TTS 완료 후 다음 발화가 PLAYING에 도달한 상태에서 중지하고, 새 발화도 완료되는지 확인한다.
    // 범위: SDK 상태를 관측하며 실제 청취 품질과 앱의 오디오 포커스 정책은 별도 검증이다.
    @Test
    fun speechOutputCompletesAndCanRestartAfterStop() {
        val values = LinkedBlockingQueue<PlaybackPhase>()
        lateinit var player: PleosSpeechPlayer
        instrumentation.runOnMainSync {
            player = PleosSpeechPlayer(context) { values.offer(it.phase) }
            player.speak("차량 정보를 확인했습니다.")
        }
        try {
            awaitPhase(values, PlaybackPhase.COMPLETE)
            instrumentation.runOnMainSync {
                player.speak("읽기를 중지합니다. 차량 정보를 읽고 있습니다.")
            }
            awaitPhase(values, PlaybackPhase.PLAYING)
            instrumentation.runOnMainSync { player.stop() }
            awaitPhase(values, PlaybackPhase.STOPPED)
            instrumentation.runOnMainSync {
                assertEquals(PlaybackPhase.STOPPED, player.state.phase)
            }
            values.clear()
            instrumentation.runOnMainSync { player.speak("다시 읽습니다.") }
            awaitPhase(values, PlaybackPhase.COMPLETE)
        } finally {
            instrumentation.runOnMainSync { player.close() }
        }
    }

    private fun awaitPhase(values: LinkedBlockingQueue<PlaybackPhase>, expected: PlaybackPhase) {
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(20)
        while (System.nanoTime() < deadline) {
            val phase = values.poll(1, TimeUnit.SECONDS) ?: continue
            assertTrue("Speech SDK reported an error", phase != PlaybackPhase.ERROR)
            if (phase == expected) return
        }
        throw AssertionError("No $expected callback from the actual speech service")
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
