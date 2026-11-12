package dev.klyves.pleos.gildongi.agent.vehicle

import dev.klyves.pleos.gildongi.agent.contract.PlaceRequest
import dev.klyves.pleos.gildongi.app.recommendation.GildongiVehicleRecommendations
import dev.klyves.pleos.gildongi.context.journey.JourneyContext
import dev.klyves.pleos.gildongi.context.journey.JourneyEntryPhase
import dev.klyves.pleos.gildongi.context.model.TripJourney
import dev.klyves.pleos.gildongi.context.model.TripSnapshot
import dev.klyves.pleos.gildongi.context.model.TripTime
import dev.klyves.pleos.gildongi.output.recommendation.VehicleAdvicePhase
import dev.klyves.pleos.vehicle.SignalStatus
import dev.klyves.pleos.vehicle.VehicleAdviceSnapshot
import dev.klyves.pleos.vehicle.VehicleSignal
import dev.klyves.pleos.vehicle.VehicleSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GildongiVehicleRecommendationsTest {
    @Test
    fun observationsNeverStartARecommendationOrLookup() {
        val f = Fixture()
        f.owner.onTripUpdated()
        assertEquals(VehicleAdvicePhase.IDLE, f.owner.state.value.phase)
        assertTrue(f.lookups.isEmpty())
        f.owner.request()
        assertEquals(VehicleAdvicePhase.READY, f.owner.state.value.phase)
        assertTrue(f.lookups.isEmpty())
        f.owner.findPlace()
        assertEquals(listOf(PlaceRequest.CAFE), f.lookups)
    }

    @Test
    fun leavingParkInvalidatesTheActionAndDoesNotReplayItOnReturn() {
        val f = Fixture()
        f.owner.request()
        f.parked = false
        f.owner.onTripUpdated()
        f.parked = true
        f.owner.onTripUpdated()
        f.owner.read()
        f.owner.findPlace()
        assertEquals(VehicleAdvicePhase.CHANGED, f.owner.state.value.phase)
        assertTrue(f.lookups.isEmpty())
        assertEquals(0, f.reads)
    }

    @Test
    fun changedEvidenceBlocksAnOldActionEvenBeforeTheUpdateCallback() {
        val f = Fixture()
        f.owner.request()
        f.trip = f.trip.copy(vehicle = VehicleSnapshot())
        f.owner.findPlace()
        assertTrue(f.lookups.isEmpty())
        f.owner.onTripUpdated()
        assertEquals(VehicleAdvicePhase.CHANGED, f.owner.state.value.phase)
    }

    @Test
    fun sessionAndExpiryAreCheckedAgainForSpeechAndLookup() {
        for (change in listOf<(Fixture) -> Unit>(
            { it.trip = it.trip.copy(session = 2) },
            { it.time = it.time.copy(elapsedMillis = 131_000) },
            { it.trip = it.trip.copy(journey = it.trip.journey.copy(revision = 2)) },
        )) {
            val f = Fixture()
            f.owner.request()
            change(f)
            f.owner.read()
            f.owner.findPlace()
            assertEquals(0, f.reads)
            assertTrue(f.lookups.isEmpty())
        }
    }

    @Test
    fun noActiveJourneyAsksForContextAndNavigationBlocksReading() {
        val f = Fixture()
        val active = f.trip
        f.trip =
            f.trip.copy(
                journey = f.trip.journey.copy(
                    phase = JourneyEntryPhase.AWAITING_NEW,
                    context = null,
                ),
            )
        f.owner.request()
        assertEquals(VehicleAdvicePhase.NEEDS_CONTEXT, f.owner.state.value.phase)
        f.trip = active
        f.speechAllowed = false
        f.owner.request()
        f.owner.read()
        assertEquals(0, f.reads)
        f.speechAllowed = true
        f.owner.onTripUpdated()
        f.owner.read()
        assertEquals(1, f.reads)
    }

    private class Fixture {
        var time = TripTime(100_000, 1_700_000_000_000)
        var parked = true
        var speechAllowed = true
        var reads = 0
        val lookups = mutableListOf<PlaceRequest>()
        var trip = TripSnapshot(
            TripJourney(JourneyEntryPhase.ACTIVE, "journey", JourneyContext("여행 중", 1), 1, null),
            session = 1,
            collecting = true,
            vehicle = VehicleSnapshot(
                advice = VehicleAdviceSnapshot(
                    drivingMinutes = VehicleSignal(130, SignalStatus.AVAILABLE, time.elapsedMillis),
                ),
            ),
        )
        val owner = GildongiVehicleRecommendations(
            GildongiVehicleAgent(),
            { trip },
            { time },
            { parked },
            { speechAllowed },
            { _, allowed -> if (allowed()) reads++ },
            { kind, revision ->
                assertEquals(1L, revision)
                lookups += kind
            },
        )
    }
}
