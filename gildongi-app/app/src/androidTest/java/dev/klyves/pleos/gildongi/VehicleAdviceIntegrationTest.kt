package dev.klyves.pleos.gildongi

import android.os.Bundle
import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.klyves.pleos.vehicle.SignalStatus
import dev.klyves.pleos.vehicle.VehicleMonitor
import dev.klyves.pleos.vehicle.VehicleSignal
import dev.klyves.pleos.vehicle.VehicleSnapshot
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

// 범위: 실제 Pleos 서비스에 공통 VehicleMonitor를 직접 연결하는 SDK 계측이며 MainActivity→Context Engine→차량 Agent 연결은 실행하지 않는다.
// 범위: 에뮬레이터/차량의 지원 신호와 미리 설정한 콘솔값에 의존한다. 이 테스트는 차량값을 주입하지 않는다.
@RunWith(AndroidJUnit4::class)
class VehicleAdviceIntegrationTest {
    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()

    // 검증: 선택 신호 조회가 완료되고 하나 이상 사용 가능하며, 중지·재시작 후 기존에 사용 가능했던 신호를 새 시각으로 다시 수신하는지 확인한다.
    @Test
    fun publicVehicleSignalsResolveAndRecoverAfterRestart() = withMonitor { monitor, observations ->
        val initial = awaitResolved(observations)
        reportSignals("initial", initial)
        // 범위: 현재 SDK 착석값 변환 불일치로 앱이 해당 신호를 사용 불가로 두는 계약을 확인한다(ADR 0022).
        assertEquals(SignalStatus.UNSUPPORTED, initial.advice.occupiedSeatAreas.status)
        val availableIndices = initial.advice.signals.mapIndexedNotNull { index, signal ->
            index.takeIf { signal.status == SignalStatus.AVAILABLE }
        }.toSet()
        var restartedAt = 0L
        instrumentation.runOnMainSync {
            monitor.stop()
            assertTrue(monitor.state.advice.signals.all { it.status == SignalStatus.WAITING })
            // 중지 알림과 이전 관측을 먼저 비운다. start 뒤에 비우면 새 연결의 첫 유효 관측까지 버릴 수 있다.
            observations.clear()
            restartedAt = SystemClock.elapsedRealtime()
            monitor.start()
        }
        val restarted = awaitResolved(observations, availableIndices, restartedAt)
        assertEquals(SignalStatus.UNSUPPORTED, restarted.advice.occupiedSeatAreas.status)
        reportSignals("restarted", restarted)
    }

    // 검증: 명시적으로 준비한 콘솔의 문·창문·와이퍼 값과 실제 SDK 관측값을 대조한다. 주행 시간은 인수를 준 경우 추가 확인한다.
    // 전제: -e verifyVehicleConsole true와 -e doorsOpen/-e windowsOpen/-e wipersActive의 true/false 값이 모두 필요하다.
    // 범위: 콘솔 검증을 선택하지 않은 기본 실행에서는 건너뛰며, 선택한 실행에서 필수 기대값 누락은 실패한다.
    @Test
    fun publicVehicleSignalsMatchExplicitConsoleFixture() {
        val args = InstrumentationRegistry.getArguments()
        assumeTrue(
            "Console comparison requires an explicit prepared fixture",
            args.getString("verifyVehicleConsole") == "true",
        )
        fun expectedBoolean(name: String): Boolean {
            val value = args.getString(name)
            assertNotNull("Console comparison requires -e $name true/false", value)
            return requireNotNull(value).toBooleanStrict()
        }
        val doorsOpen = expectedBoolean("doorsOpen")
        val windowsOpen = expectedBoolean("windowsOpen")
        val wipersActive = expectedBoolean("wipersActive")
        withMonitor { _, observations ->
            val current = awaitResolved(observations)
            assertConsoleValue("doorsOpen", doorsOpen, current.advice.doorsOpen)
            assertConsoleValue("windowsOpen", windowsOpen, current.advice.windowsOpen)
            assertConsoleValue("wipersActive", wipersActive, current.advice.wipersActive)
            args.getString("minutes")?.toInt()?.let {
                assertConsoleValue("minutes", it, current.advice.drivingMinutes)
            }
            reportSignals("console", current)
        }
    }

    private fun withMonitor(check: (VehicleMonitor, LinkedBlockingQueue<VehicleSnapshot>) -> Unit) {
        val observations = LinkedBlockingQueue<VehicleSnapshot>()
        lateinit var monitor: VehicleMonitor
        instrumentation.runOnMainSync {
            monitor =
                VehicleMonitor(instrumentation.targetContext, true, { observations.offer(it) }, {})
            monitor.start()
        }
        try {
            check(monitor, observations)
        } finally {
            instrumentation.runOnMainSync { monitor.close() }
        }
    }

    private fun awaitResolved(
        observations: LinkedBlockingQueue<VehicleSnapshot>,
        requiredAvailableIndices: Set<Int> = emptySet(),
        observedAfterMillis: Long = 0L,
    ): VehicleSnapshot {
        var last = VehicleSnapshot()
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(15)
        fun ready(snapshot: VehicleSnapshot): Boolean {
            val signals = snapshot.advice.signals
            return signals.none { it.status == SignalStatus.WAITING } &&
                signals.any { it.status == SignalStatus.AVAILABLE } &&
                requiredAvailableIndices.all { index ->
                    signals[index].status == SignalStatus.AVAILABLE &&
                        signals[index].updatedAtMillis >= observedAfterMillis
                }
        }
        while (System.nanoTime() < deadline) {
            last =
                observations.poll(
                    (deadline - System.nanoTime()).coerceAtLeast(0),
                    TimeUnit.NANOSECONDS,
                )
                    ?: break
            if (ready(last)) return last
        }
        assertTrue(
            "Every optional read must resolve or report unavailable: ${last.advice.signals}",
            last.advice.signals.none {
                it.status ==
                    SignalStatus.WAITING
            },
        )
        assertTrue(
            "At least one public vehicle observation must be available",
            last.advice.signals.any {
                it.status ==
                    SignalStatus.AVAILABLE
            },
        )
        assertTrue(
            "Previously available advice signals must recover with observations after restart: ${last.advice.signals}",
            ready(last),
        )
        return last
    }

    private fun <T> assertConsoleValue(name: String, expected: T, signal: VehicleSignal<T>) {
        assertEquals(
            "$name must be available for console comparison",
            SignalStatus.AVAILABLE,
            signal.status,
        )
        assertEquals("$name must match the prepared console fixture", expected, signal.value)
    }

    private fun reportSignals(stage: String, snapshot: VehicleSnapshot) {
        instrumentation.sendStatus(
            0,
            Bundle().apply {
                putString("adviceSignalStage", stage)
                putString(
                    "adviceSignalStatuses",
                    snapshot.advice.signals.joinToString {
                        it.status.name
                    },
                )
            },
        )
    }
}
