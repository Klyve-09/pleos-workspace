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

class TripContextEngineTest {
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

    @Test
    fun cachedLocationWithOldUtcTimeIsStaleEvenWhenJustReceived() {
        val rig = Rig()
        rig.location(rig.time.utcMillis - 15_001)
        assertEquals(SignalStatus.STALE, rig.snapshot.quality[TripSignal.LOCATION])
        assertTrue(rig.snapshot.location.wgs84 != null)
        assertEquals(TripMotion.UNKNOWN, rig.snapshot.motion)
    }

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
