package dev.klyves.pleos.gildongi.app.recommendation

import dev.klyves.pleos.gildongi.agent.contract.GildongiClock
import dev.klyves.pleos.gildongi.agent.contract.GildongiJourneySession
import dev.klyves.pleos.gildongi.agent.contract.RecommendationStatus
import dev.klyves.pleos.gildongi.context.journey.JourneyContext
import dev.klyves.pleos.gildongi.context.journey.JourneyEntryPhase
import dev.klyves.pleos.gildongi.context.model.TripJourney
import dev.klyves.pleos.gildongi.context.model.TripMotion
import dev.klyves.pleos.gildongi.context.model.TripSnapshot
import dev.klyves.pleos.gildongi.context.model.TripTime
import dev.klyves.pleos.gildongi.input.command.RecommendationStart
import dev.klyves.pleos.gildongi.output.recommendation.RecommendationCard
import dev.klyves.pleos.gildongi.output.recommendation.RecommendationCardEntry
import dev.klyves.pleos.gildongi.output.recommendation.RecommendationOutput
import org.junit.Assert.assertEquals
import org.junit.Test

// Uses a controlled clock and admission port; no SDK, HTTP or real elapsed-time waits.
class GildongiParkedRecommendationsTest {
    @Test
    fun aCancelledForegroundRefreshCanRestartAfterReturningToTheSameStop() {
        val fixture = Fixture()
        fixture.update()
        fixture.advance(1_500)
        assertEquals(1, fixture.calls)
        fixture.automatic.pause(retry = true)
        fixture.update()
        fixture.advance(1_500)
        assertEquals(2, fixture.calls)
    }

    @Test
    fun parkingStartsOneRequestWithoutVoiceAndTicksDoNotDuplicateIt() {
        val fixture = Fixture()
        fixture.update()
        fixture.advance(1_499)
        assertEquals(0, fixture.calls)
        fixture.advance(1)
        assertEquals(1, fixture.calls)
        repeat(100) { fixture.advance(500) }
        assertEquals(1, fixture.calls)
    }

    @Test
    fun missingMapLocationAndRouteWaitForReadinessWithoutConsumingTheAttempt() {
        val fixture = Fixture()
        fixture.update()
        for (result in listOf(
            RecommendationStart.NEEDS_MAP,
            RecommendationStart.NEEDS_LOCATION,
            RecommendationStart.NEEDS_ROUTE,
        )) {
            fixture.result = result
            fixture.advance(1_500)
            assertEquals(result.feedback, fixture.waiting.last())
        }
        fixture.result = RecommendationStart.STARTED
        fixture.advance(500)
        val calls = fixture.calls
        fixture.advance(5_000)
        assertEquals(calls, fixture.calls)
    }

    @Test
    fun failedOrEmptyRequestsAreNotRepeatedUntilTheNextStop() {
        for (status in listOf(
            RecommendationStatus.NO_PLACE,
            RecommendationStatus.DEFERRED,
            RecommendationStatus.UNAVAILABLE,
            RecommendationStatus.NEEDS_KEY,
        )) {
            val fixture = Fixture()
            fixture.update()
            fixture.advance(1_500)
            fixture.output = RecommendationOutput(status)
            fixture.advance(120_000)
            assertEquals(1, fixture.calls)
            fixture.trip = fixture.trip.copy(motion = TripMotion.SIGNAL_WAIT)
            fixture.update()
            fixture.trip = fixture.trip.copy(motion = TripMotion.PARKED)
            fixture.update()
            fixture.advance(1_500)
            assertEquals(2, fixture.calls)
        }
    }

    @Test
    fun aValidCardIsKeptAndItsExpiryTriggersAFreshRequest() {
        val fixture = Fixture()
        fixture.output = RecommendationOutput(
            RecommendationStatus.SELECTED,
            RecommendationCardEntry(
                1,
                GildongiJourneySession.from(fixture.trip)!!,
                RecommendationCard.Checklist(listOf("saved place")),
                60_000,
            ),
        )
        fixture.update()
        fixture.advance(59_999)
        assertEquals(0, fixture.calls)
        fixture.output = RecommendationOutput(RecommendationStatus.EXPIRED)
        fixture.update()
        fixture.advance(1_500)
        assertEquals(1, fixture.calls)
    }

    @Test
    fun anExplicitSearchIsNotDuplicatedAfterItFinishesWithoutACard() {
        val fixture = Fixture()
        fixture.output = RecommendationOutput(RecommendationStatus.SEARCHING)
        fixture.update()
        fixture.advance(5_000)
        fixture.output = RecommendationOutput(RecommendationStatus.DEFERRED)
        fixture.advance(5_000)
        assertEquals(0, fixture.calls)
    }

    @Test
    fun drivingDZeroInactiveJourneyAndBackgroundNeverStartARequest() {
        val fixture = Fixture()
        for (motion in listOf(TripMotion.MOVING, TripMotion.SIGNAL_WAIT, TripMotion.UNKNOWN)) {
            fixture.trip = fixture.trip.copy(motion = motion)
            fixture.update()
            fixture.advance(5_000)
        }
        fixture.trip = fixture.trip.copy(motion = TripMotion.PARKED, collecting = false)
        fixture.advance(5_000)
        fixture.trip = fixture.trip.copy(collecting = true)
        fixture.allowed = false
        fixture.advance(5_000)
        assertEquals(0, fixture.calls)
        fixture.allowed = true
        fixture.update()
        fixture.advance(1_000)
        fixture.automatic.pause()
        fixture.advance(1_000)
        assertEquals(0, fixture.calls)
        fixture.advance(1_500)
        assertEquals(1, fixture.calls)
    }

    @Test
    fun aNewContextCanRequestAgainAfterAnEmptyResult() {
        val fixture = Fixture()
        fixture.update()
        fixture.advance(1_500)
        fixture.output = RecommendationOutput(RecommendationStatus.NO_PLACE)
        fixture.trip = fixture.trip.copy(
            journey = fixture.trip.journey.copy(
                context = JourneyContext("출근 중", 2),
                revision = 2,
            ),
        )
        fixture.update()
        fixture.advance(1_500)
        assertEquals(2, fixture.calls)
        assertEquals(2L, fixture.revision)
    }

    private class Fixture {
        var now = 0L
        var calls = 0
        var revision = 0L
        var allowed = true
        var result = RecommendationStart.STARTED
        var output = RecommendationOutput()
        val waiting = mutableListOf<RecommendationStatus>()
        var trip = TripSnapshot(
            TripJourney(JourneyEntryPhase.ACTIVE, "journey", JourneyContext("여행 중", 1), 1, null),
            session = 1,
            collecting = true,
            motion = TripMotion.PARKED,
        )
        val automatic = GildongiParkedRecommendations(
            object : GildongiClock {
                override fun now() = TripTime(now, now)
            },
            {
                calls++
                revision = it
                result
            },
            waiting::add,
        )
        fun update() = automatic.update(trip, allowed, output)
        fun advance(millis: Long) {
            now += millis
            update()
        }
    }
}
