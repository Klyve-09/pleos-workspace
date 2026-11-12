package dev.klyves.pleos.gildongi

import android.os.Bundle
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.klyves.pleos.vehicle.SignalStatus
import dev.klyves.pleos.vehicle.VehicleMonitor
import dev.klyves.pleos.vehicle.VehicleSnapshot
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Actual SDK reads through the shared foreground owner, without adding a sample dependency. */
@RunWith(AndroidJUnit4::class)
class VehicleAdviceIntegrationTest {
    @Test
    fun publicVehicleSignalsResolveAndMatchConsole() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val observations = LinkedBlockingQueue<VehicleSnapshot>()
        lateinit var monitor: VehicleMonitor
        instrumentation.runOnMainSync {
            monitor =
                VehicleMonitor(instrumentation.targetContext, true, { observations.offer(it) }, {})
            monitor.start()
        }
        try {
            val args = InstrumentationRegistry.getArguments()
            var last = VehicleSnapshot()
            val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(15)
            while (System.nanoTime() < deadline) {
                last = observations.poll(1, TimeUnit.SECONDS) ?: continue
                if (last.advice.signals.none { it.status == SignalStatus.WAITING }) break
            }
            assertTrue(
                "Every optional read must resolve or report unavailable",
                last.advice.signals.none {
                    it.status ==
                        SignalStatus.WAITING
                },
            )
            instrumentation.sendStatus(
                0,
                Bundle().apply {
                    putString(
                        "adviceSignalStatuses",
                        last.advice.signals.joinToString {
                            it.status.name
                        },
                    )
                },
            )
            assertTrue(
                "At least one public vehicle observation must be available",
                last.advice.signals.any {
                    it.status ==
                        SignalStatus.AVAILABLE
                },
            )
            args.getString("minutes")?.toInt()?.let {
                assertEquals(it, last.advice.drivingMinutes.value)
            }
            args.getString("doorsOpen")?.toBooleanStrict()?.let {
                assertEquals(it, last.advice.doorsOpen.value)
            }
            args.getString("windowsOpen")?.toBooleanStrict()?.let {
                assertEquals(it, last.advice.windowsOpen.value)
            }
            args.getString("wipersActive")?.toBooleanStrict()?.let {
                assertEquals(it, last.advice.wipersActive.value)
            }
            assertEquals(SignalStatus.UNSUPPORTED, last.advice.occupiedSeatAreas.status)
            instrumentation.sendStatus(
                0,
                Bundle().apply {
                    putString(
                        "adviceSignalStatuses",
                        last.advice.signals.joinToString {
                            it.status.name
                        },
                    )
                },
            )
            instrumentation.runOnMainSync {
                monitor.stop()
                assertTrue(monitor.state.advice.signals.all { it.status == SignalStatus.WAITING })
                monitor.start()
            }
            observations.clear()
            val restarted = observations.poll(5, TimeUnit.SECONDS)
            assertTrue("The same owner must reconnect", restarted != null)
        } finally {
            instrumentation.runOnMainSync { monitor.close() }
        }
    }
}
