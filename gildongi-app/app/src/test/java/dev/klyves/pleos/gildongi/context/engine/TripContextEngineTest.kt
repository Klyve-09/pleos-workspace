package dev.klyves.pleos.gildongi.context.engine

import dev.klyves.pleos.gildongi.context.event.TripChange
import dev.klyves.pleos.gildongi.context.journey.JourneyActivation
import dev.klyves.pleos.gildongi.context.journey.JourneyEntryState
import dev.klyves.pleos.gildongi.context.journey.RecentJourney
import dev.klyves.pleos.gildongi.context.model.EnergyReserveStatus
import dev.klyves.pleos.gildongi.context.model.EtaChangeStatus
import dev.klyves.pleos.gildongi.context.model.GuidanceEnd
import dev.klyves.pleos.gildongi.context.model.TripConflict
import dev.klyves.pleos.gildongi.context.model.TripFix
import dev.klyves.pleos.gildongi.context.model.TripInput
import dev.klyves.pleos.gildongi.context.model.TripJourney
import dev.klyves.pleos.gildongi.context.model.TripLocation
import dev.klyves.pleos.gildongi.context.model.TripMotion
import dev.klyves.pleos.gildongi.context.model.TripNavigation
import dev.klyves.pleos.gildongi.context.model.TripRouteProgress
import dev.klyves.pleos.gildongi.context.model.TripSignal
import dev.klyves.pleos.gildongi.context.model.TripTime
import dev.klyves.pleos.gildongi.context.model.VehicleGpsMismatch
import dev.klyves.pleos.vehicle.SignalStatus
import dev.klyves.pleos.vehicle.VehicleGear
import dev.klyves.pleos.vehicle.VehicleSignal
import dev.klyves.pleos.vehicle.VehicleSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

// 범위: 실제 Context Engine과 감지기를 사용하되 SDK 어댑터를 건너뛰고 순차 입력·수동 시각으로 상태를 만든다.
// 범위: 실제 500ms 타이머·메인 스레드 수집·GPS 변환·Kakao 콜백 순서와 UI/음성 출력은 이 테스트에서 실행하지 않는다.
class TripContextEngineTest {
    // 검증: 같은 차속의 새 관측은 신선도를 갱신하지만 같은 시각의 캐시 재전달은 갱신하지 않으며 만료·복구의 가용성 이벤트를 남긴다.
    @Test
    fun identicalSpeedMeasurementsKeepSpeedFreshButCacheDoesNot() {
        val rig = Rig()
        rig.vehicle(0f, VehicleGear.PARK)
        rig.advance(2_000)
        rig.vehicle(0f, VehicleGear.PARK)
        rig.advance(2_000)
        assertEquals(TripMotion.PARKED, rig.snapshot.motion)
        val cached = rig.snapshot.vehicle
        rig.send(TripInput.Vehicle(cached))
        rig.advance(1_001)

        assertEquals(SignalStatus.STALE, rig.snapshot.quality[TripSignal.SPEED])
        assertEquals(0f, rig.snapshot.vehicle.speedMetersPerSecond.value)
        assertEquals(TripMotion.UNKNOWN, rig.snapshot.motion)
        rig.vehicle(0f, VehicleGear.PARK)
        assertEquals(TripMotion.PARKED, rig.snapshot.motion)
        assertTrue(rig.changes.filterIsInstance<TripChange.MotionChanged>().isEmpty())
        assertEquals(
            listOf(SignalStatus.AVAILABLE, SignalStatus.STALE, SignalStatus.AVAILABLE),
            rig.changes.filterIsInstance<TripChange.AvailabilityChanged>()
                .filter { it.signal == TripSignal.SPEED }.map { it.to },
        )
    }

    // 검증: P·0에서 D·0, 양수 차속, 음수 차속, R·0으로 바꿀 때 이동 분류 변경 이벤트의 순서와 중복 생략을 확인한다.
    @Test
    fun vehicleMotionTransitionsUseSignedSpeedAndGear() {
        val rig = Rig()
        rig.vehicle(0f, VehicleGear.PARK)
        rig.vehicle(0f, VehicleGear.DRIVE)
        rig.vehicle(40f / 3.6f, VehicleGear.DRIVE)
        rig.vehicle(-2f, VehicleGear.REVERSE)
        rig.vehicle(0f, VehicleGear.REVERSE)
        assertEquals(
            listOf(
                TripChange.MotionChanged(TripMotion.PARKED, TripMotion.SIGNAL_WAIT),
                TripChange.MotionChanged(TripMotion.SIGNAL_WAIT, TripMotion.MOVING),
                TripChange.MotionChanged(TripMotion.MOVING, TripMotion.OTHER_STOPPED),
            ),
            rig.changes.filterIsInstance<TripChange.MotionChanged>(),
        )
    }

    // 검증: P·비영 차속 모순은 새 관측으로 확정하고 신호 만료·복구 때 중복 이벤트 없이 유지하다 P·0에서 해소한다.
    @Test
    fun parkConflictRequiresNewSpeedEvidenceAndSurvivesAnUnknownIntervalWithoutDuplicate() {
        val rig = Rig()
        rig.vehicle(5f, VehicleGear.PARK)
        rig.advance(1_500)
        assertEquals(TripConflict.PENDING, rig.snapshot.parkSpeedConflict)
        assertEquals(TripMotion.UNKNOWN, rig.snapshot.motion)
        rig.vehicle(5f, VehicleGear.PARK)
        assertEquals(TripConflict.ACTIVE, rig.snapshot.parkSpeedConflict)
        rig.advance(3_001)
        assertEquals(TripConflict.UNKNOWN, rig.snapshot.parkSpeedConflict)
        rig.vehicle(5f, VehicleGear.PARK)
        assertEquals(TripConflict.ACTIVE, rig.snapshot.parkSpeedConflict)
        rig.vehicle(0f, VehicleGear.PARK)
        assertEquals(TripConflict.CLEAR, rig.snapshot.parkSpeedConflict)
        assertEquals(
            listOf(
                TripChange.ParkSpeedConflictChanged(true),
                TripChange.ParkSpeedConflictChanged(false),
            ),
            rig.changes.filterIsInstance<TripChange.ParkSpeedConflictChanged>(),
        )
    }

    // 검증: 경로별 진행 정보·예상 도착 시각·거리 여유를 계산하고 과거 경로·다른 경로 진행 정보·오래된 위치는 판단에서 제외한다.
    @Test
    fun progressIsScopedToCurrentRouteAndFreshLocation() {
        val rig = Rig()
        rig.location()
        rig.send(
            TripInput.Vehicle(
                VehicleSnapshot(
                    rangeMeters = VehicleSignal.received(100_000f, rig.time.elapsedMillis),
                    fuelPercent = VehicleSignal(status = SignalStatus.UNSUPPORTED),
                    batteryPercent = VehicleSignal.received(62, rig.time.elapsedMillis),
                ),
            ),
        )
        val first = rig.route(1)
        rig.send(TripInput.Navigation(first))
        assertEquals(-20_000.0, rig.snapshot.rangeMarginMeters)
        assertEquals(
            rig.time.utcMillis + 7_200_000,
            rig.snapshot.routeProgress?.estimatedArrivalUtcMillis,
        )
        assertEquals(SignalStatus.UNSUPPORTED, rig.snapshot.quality[TripSignal.FUEL])
        assertEquals(SignalStatus.AVAILABLE, rig.snapshot.quality[TripSignal.BATTERY])
        rig.send(
            TripInput.Navigation(
                first.copy(progress = first.progress?.copy(remainingMeters = 121_000)),
            ),
        )
        assertEquals(1, rig.changes.count { it == TripChange.RouteChanged })

        val second = rig.route(2)
        rig.send(TripInput.Navigation(second.copy(progress = first.progress)))
        assertNull(rig.snapshot.routeProgress)
        assertNull(rig.snapshot.navigation.progress)
        rig.send(TripInput.Navigation(first))
        assertEquals(2L, rig.snapshot.navigation.routeRevision)
        assertNull(rig.snapshot.routeProgress)
        rig.send(TripInput.Navigation(second))
        rig.advance(15_001)
        assertEquals(SignalStatus.STALE, rig.snapshot.quality[TripSignal.LOCATION])
        assertEquals(SignalStatus.STALE, rig.snapshot.quality[TripSignal.ROUTE_PROGRESS])
        assertNull(rig.snapshot.rangeMarginMeters)
        assertEquals(120_000, rig.snapshot.navigation.progress?.remainingMeters)
    }

    // 검증: 지금 받은 위치라도 원본 UTC 시각이 15초를 넘으면 STALE로 표시하고 위치만으로 정차를 추정하지 않는다.
    @Test
    fun cachedLocationWithOldUtcTimeIsStaleEvenWhenJustReceived() {
        val rig = Rig()
        rig.location(rig.time.utcMillis - 15_001)
        assertEquals(SignalStatus.STALE, rig.snapshot.quality[TripSignal.LOCATION])
        assertTrue(rig.snapshot.location.wgs84 != null)
        assertEquals(TripMotion.UNKNOWN, rig.snapshot.motion)
    }

    // 검증: 새 여정은 이전 경로를 폐기하고 수집 중지·재시작 뒤 이전 세션의 안내 입력을 무시한다.
    // 범위: 엔진 start/stop 직접 호출이며 Activity 수명과 SDK 구독 해제의 연결은 포함하지 않는다.
    @Test
    fun journeyReplacementAndForegroundRestartDiscardPreviousRouteAndSession() {
        val rig = Rig()
        val first = JourneyEntryState().openSituation("여행 중", 1L, "first")
        rig.send(TripInput.Entry(TripJourney.from(first)))
        rig.send(TripInput.Navigation(rig.route(1)))
        val second = first.openSituation("여행 중", 2L, "second")
        rig.send(TripInput.Entry(TripJourney.from(second)))
        assertEquals(listOf(TripChange.JourneyActivated(JourneyActivation.NEW)), rig.changes)
        rig.send(TripInput.Navigation(rig.route(1)))
        assertNull(rig.snapshot.navigation.routeRevision)

        val oldSession = rig.session
        rig.engine.stop(oldSession)
        assertFalse(rig.snapshot.collecting)
        rig.session = rig.engine.start(TripJourney.from(second), rig.time)
        rig.engine.submit(oldSession, TripInput.Navigation(rig.route(2)), rig.time)
        assertNull(rig.snapshot.navigation.routeRevision)
        assertEquals("second", rig.snapshot.journey.id)
        assertTrue(rig.changes.isEmpty())
    }

    // 검증: 이전 이동 확인 상태에서는 맥락 활성화 이벤트가 없고 같은 계속하기 입력을 반복해도 활성화 이벤트는 한 번만 기록한다.
    @Test
    fun confirmationHasNoActivationAndContinueIsEmittedOnce() {
        val rig = Rig()
        val entry = JourneyEntryState().loaded(RecentJourney("id", "출근 중", 1), 2)
        rig.send(TripInput.Entry(TripJourney.from(entry)))
        assertNull(rig.snapshot.journey.context)
        assertTrue(rig.changes.none { it is TripChange.JourneyActivated })
        val continued = TripInput.Entry(TripJourney.from(entry.continueJourney(3)))
        rig.send(continued)
        rig.send(continued)
        assertEquals("id", rig.snapshot.journey.id)
        assertEquals(
            listOf(TripChange.JourneyActivated(JourneyActivation.CONTINUED)),
            rig.changes.filterIsInstance<TripChange.JourneyActivated>(),
        )
    }

    // 검증: 빈 상태에서 새 여정으로 시작하면 활성화 이벤트를 만들고 이미 활성인 상태를 기준으로 만든 엔진은 시작 때 반복하지 않는다.
    @Test
    fun launchEmitsNewEntryButRestoredEntryIsOnlyTheBaseline() {
        val entry = TripJourney.from(JourneyEntryState())
        val active = TripJourney.from(JourneyEntryState().openSituation("여행 중", 1, "id"))
        val time = TripTime(10_000, 1_800_000_000_000)
        val launched = TripContextEngine(entry)
        launched.start(active, time)
        assertEquals(
            TripChange.JourneyActivated(JourneyActivation.NEW),
            launched.state.value.recentEvents.single().change,
        )
        val restored = TripContextEngine(active)
        restored.start(active, time)
        assertTrue(restored.state.value.recentEvents.isEmpty())
    }

    // 검증: 안내 시작·종료를 30회 순차 주입하면 최근 이벤트를 64개로 제한하고 버린 번호·남은 순서·마지막 경로 번호를 보존한다.
    // 범위: 동시 콜백이나 StateFlow 소비자의 실제 누락 복구를 실행하는 검증은 아니다.
    @Test
    fun rapidGuidanceEventsAreOrderedAndOverflowIsVisible() {
        val rig = Rig()
        repeat(30) { index ->
            rig.send(TripInput.Navigation(rig.route(index + 1L)))
            rig.send(
                TripInput.Navigation(
                    TripNavigation(
                        status = SignalStatus.AVAILABLE,
                        guidanceEnd = GuidanceEnd.UNKNOWN,
                    ),
                ),
            )
        }
        val state = rig.engine.state.value
        assertEquals(64, state.recentEvents.size)
        assertTrue(state.discardedThrough > 0)
        assertEquals(state.discardedThrough + 1, state.recentEvents.first().sequence)
        assertTrue(state.recentEvents.zipWithNext().all { (a, b) -> b.sequence == a.sequence + 1 })
        assertEquals(
            listOf(
                TripChange.RouteChanged,
                TripChange.GuidanceStarted,
                TripChange.GuidanceEnded(GuidanceEnd.UNKNOWN),
            ),
            state.recentEvents.filterNot {
                it.change is TripChange.AvailabilityChanged
            }.takeLast(3).map { it.change },
        )
        assertEquals(30L, state.recentEvents.last().routeRevision)
    }

    // 검증: P·0에 이동 GPS 좌표가 계속 들어오면 정차 분류를 유지한 채 불일치를 확정하고 공백 후 일치 관측에서 해소한다.
    @Test
    fun movingGpsConfirmsConflictWithoutChangingParkedAndClearsAfterAgreement() {
        val rig = Rig()
        val mismatch = VehicleGpsMismatch.GPS_MOVING_WHILE_STOPPED
        var latitude = 37.0
        repeat(9) {
            rig.advance(1_000)
            rig.vehicle(0f, VehicleGear.PARK)
            rig.location(latitude = latitude)
            latitude += 0.00005
        }
        assertEquals(TripMotion.PARKED, rig.snapshot.motion)
        assertEquals(TripConflict.ACTIVE, rig.snapshot.vehicleGps.status)
        assertEquals(mismatch, rig.snapshot.vehicleGps.confirmedMismatch)

        rig.advance(3_100)
        assertEquals(TripConflict.UNKNOWN, rig.snapshot.vehicleGps.status)
        assertTrue(rig.snapshot.vehicleGps.blocksRouteDecisions)
        repeat(9) {
            rig.advance(1_000)
            rig.vehicle(0f, VehicleGear.PARK)
            rig.location(latitude = latitude)
        }
        assertEquals(TripConflict.CLEAR, rig.snapshot.vehicleGps.status)
        assertEquals(
            listOf(
                TripChange.VehicleGpsConflictChanged(null, mismatch),
                TripChange.VehicleGpsConflictChanged(mismatch, null),
            ),
            rig.changes.filterIsInstance<TripChange.VehicleGpsConflictChanged>(),
        )
    }

    // 검증: 같은 위치 캐시와 8초 지연 원본은 차량/GPS 불일치 확정에 쓰지 않고 새 정지 위치 관측만으로 주행 차량과의 불일치를 확정한다.
    @Test
    fun cachedFixesCannotConfirmStationaryGpsButNewFixesCan() {
        val rig = Rig()
        rig.vehicle(11f, VehicleGear.DRIVE)
        rig.location()
        val cached = rig.snapshot.location
        repeat(7) {
            rig.advance(1_000)
            rig.vehicle(11f, VehicleGear.DRIVE)
            rig.send(TripInput.Location(cached))
        }
        assertEquals(TripConflict.UNKNOWN, rig.snapshot.vehicleGps.status)
        assertNull(rig.snapshot.vehicleGps.confirmedMismatch)
        repeat(7) {
            rig.advance(1_000)
            rig.vehicle(11f, VehicleGear.DRIVE)
            rig.location(timestamp = rig.time.utcMillis - 8_000)
        }
        assertEquals(SignalStatus.AVAILABLE, rig.snapshot.quality[TripSignal.LOCATION])
        assertEquals(TripConflict.UNKNOWN, rig.snapshot.vehicleGps.status)
        repeat(8) {
            rig.advance(1_000)
            rig.vehicle(11f, VehicleGear.DRIVE)
            rig.location()
        }
        assertEquals(TripMotion.MOVING, rig.snapshot.motion)
        assertEquals(
            VehicleGpsMismatch.GPS_STILL_WHILE_MOVING,
            rig.snapshot.vehicleGps.confirmedMismatch,
        )
    }

    // 검증: 정상 남은 시간 감소·UTC 시각 변경은 지연으로 보지 않고 30초 지연이 지속될 때 한 번 감지하며 새 경로는 기준을 재설정한다.
    @Test
    fun etaIgnoresCountdownAndWallClockStepThenConfirmsSustainedDelay() {
        val rig = Rig()
        rig.activate()
        repeat(30) { second ->
            rig.advance(1_000)
            if (second == 10) rig.time = rig.time.copy(utcMillis = rig.time.utcMillis + 60_000)
            rig.location()
            rig.progress(1, 7_200 - second)
        }
        assertEquals(EtaChangeStatus.MONITORING, rig.snapshot.etaChangeStatus)
        assertTrue(rig.changes.filterIsInstance<TripChange.EtaChanged>().isEmpty())
        repeat(4) { second ->
            rig.advance(1_000)
            rig.location()
            rig.progress(1, 7_200 - 30 - second + 30)
        }
        assertEquals(
            30L,
            rig.changes.filterIsInstance<TripChange.EtaChanged>().single().deltaSeconds,
        )
        rig.progress(2, 20_000)
        assertEquals(1, rig.changes.filterIsInstance<TripChange.EtaChanged>().size)
        assertEquals(EtaChangeStatus.MONITORING, rig.snapshot.etaChangeStatus)
    }

    // 검증: 거리 여유 10km 경계의 흔들림은 무시하고 부족 지속 후 상태를 유지하다 15km 회복 근거가 지속될 때만 해소한다.
    @Test
    fun energyHysteresisSurvivesMissingRangeAndRequiresNewEvidenceToRecover() {
        val rig = Rig()
        rig.activate()
        fun observe(range: Float?) {
            rig.advance(1_000)
            rig.location()
            if (range != null) rig.range(range)
            rig.progress(1, 7_200)
        }
        observe(139_000f)
        repeat(3) {
            observe(129_900f)
            observe(130_100f)
        }
        assertTrue(rig.changes.filterIsInstance<TripChange.EnergyReserveChanged>().isEmpty())
        observe(130_000f)
        assertEquals(EnergyReserveStatus.LOW_PENDING, rig.snapshot.energyReserveStatus)
        repeat(3) { observe(130_000f) }
        assertEquals(EnergyReserveStatus.LOW, rig.snapshot.energyReserveStatus)
        repeat(6) { observe(null) }
        assertEquals(SignalStatus.STALE, rig.snapshot.quality[TripSignal.RANGE])
        assertEquals(EnergyReserveStatus.HELD, rig.snapshot.energyReserveStatus)
        repeat(5) { observe(132_000f) }
        assertEquals(EnergyReserveStatus.LOW, rig.snapshot.energyReserveStatus)
        repeat(5) { observe(135_000f) }
        assertEquals(EnergyReserveStatus.SUFFICIENT, rig.snapshot.energyReserveStatus)
        assertEquals(
            listOf(
                TripChange.EnergyReserveChanged(true, 10_000.0),
                TripChange.EnergyReserveChanged(false, 15_000.0),
            ),
            rig.changes.filterIsInstance<TripChange.EnergyReserveChanged>(),
        )
    }

    private class Rig {
        private val entry = TripJourney.from(JourneyEntryState())
        val engine = TripContextEngine(entry)
        var time = TripTime(10_000, 1_800_000_000_000)
        var session = engine.start(entry, time)
        val snapshot get() = engine.state.value.snapshot
        val changes get() = engine.state.value.recentEvents.map { it.change }

        fun send(input: TripInput) = engine.submit(session, input, time)

        fun advance(millis: Long) {
            time = TripTime(time.elapsedMillis + millis, time.utcMillis + millis)
            send(TripInput.Tick)
        }

        fun vehicle(speed: Float, gear: VehicleGear) = send(
            TripInput.Vehicle(
                snapshot.vehicle.copy(
                    speedMetersPerSecond = VehicleSignal.received(speed, time.elapsedMillis),
                    gear = VehicleSignal.received(gear, time.elapsedMillis),
                ),
            ),
        )

        fun location(timestamp: Long = time.utcMillis, latitude: Double = 37.0) = send(
            TripInput.Location(
                TripLocation(
                    SignalStatus.AVAILABLE,
                    TripFix(latitude, 127.0, 0.0, 0f, 1f, timestamp, time.elapsedMillis),
                ),
            ),
        )

        fun activate() = send(
            TripInput.Entry(TripJourney.from(JourneyEntryState().openSituation("여행 중", 1, "id"))),
        )

        fun range(meters: Float) = send(
            TripInput.Vehicle(
                snapshot.vehicle.copy(
                    rangeMeters = VehicleSignal.received(meters, time.elapsedMillis),
                ),
            ),
        )

        fun progress(revision: Long, seconds: Int) {
            val navigation = route(revision)
            send(
                TripInput.Navigation(
                    navigation.copy(
                        progress = navigation.progress?.copy(remainingSeconds = seconds),
                    ),
                ),
            )
        }

        fun route(revision: Long) = TripNavigation(
            SignalStatus.AVAILABLE,
            routeRevision = revision,
            routeUpdatedAtElapsedMillis = time.elapsedMillis,
            guiding = true,
            progress = TripRouteProgress(
                revision,
                120_000,
                7_200,
                time.utcMillis,
                time.elapsedMillis,
            ),
        )
    }
}
