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
import org.junit.BeforeClass
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SdkIntegrationTest {
    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    private val context get() = instrumentation.targetContext

    @Test
    fun vehicleSignalsMatchConsole() {
        val values = LinkedBlockingQueue<VehicleSnapshot>()
        val observations = LinkedBlockingQueue<VehicleSnapshot>()
        lateinit var monitor: VehicleMonitor
        instrumentation.runOnMainSync {
            monitor = VehicleMonitor(context, { observations.offer(it) }) { values.offer(it) }
            monitor.start()
        }
        try {
            val args = InstrumentationRegistry.getArguments()
            val expectedGear = args.getString("gear")
            val expectedRange = args.getString("range")?.toFloat()
            val expectedBattery = args.getString("battery")?.toInt()
            val expectedSpeed = args.getString("speed")?.toFloat()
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
                    (expectedGear == null || last.gear.value?.name == expectedGear) &&
                    (
                        expectedSpeed == null ||
                            kotlin.math.abs(actualSpeed - expectedSpeed) < 0.1f
                        ) &&
                    (expectedRange == null || last.rangeMeters.value == expectedRange) &&
                    (expectedBattery == null || last.batteryPercent.value == expectedBattery)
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
                player.stop()
            }
            Thread.sleep(800)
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
