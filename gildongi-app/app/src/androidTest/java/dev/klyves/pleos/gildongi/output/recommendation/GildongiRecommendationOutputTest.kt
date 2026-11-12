package dev.klyves.pleos.gildongi.output.recommendation

import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.klyves.pleos.gildongi.agent.contract.GildongiAgentInput
import dev.klyves.pleos.gildongi.agent.contract.GildongiAgentResult
import dev.klyves.pleos.gildongi.agent.contract.GildongiClock
import dev.klyves.pleos.gildongi.agent.contract.GildongiJourneySession
import dev.klyves.pleos.gildongi.agent.contract.GildongiPreparedRecommendation
import dev.klyves.pleos.gildongi.agent.contract.GildongiRequestSource
import dev.klyves.pleos.gildongi.agent.contract.PlacePoint
import dev.klyves.pleos.gildongi.agent.contract.PlaceRequest
import dev.klyves.pleos.gildongi.agent.contract.RecommendationPlace
import dev.klyves.pleos.gildongi.agent.contract.RecommendationResult
import dev.klyves.pleos.gildongi.agent.contract.RecommendationStatus
import dev.klyves.pleos.gildongi.agent.contract.RoadEstimate
import dev.klyves.pleos.gildongi.agent.contract.VerifiedPlace
import dev.klyves.pleos.gildongi.agent.travel.GildongiTravelPolicy
import dev.klyves.pleos.gildongi.context.journey.JourneyContext
import dev.klyves.pleos.gildongi.context.journey.JourneyEntryPhase
import dev.klyves.pleos.gildongi.context.model.TripFix
import dev.klyves.pleos.gildongi.context.model.TripJourney
import dev.klyves.pleos.gildongi.context.model.TripLocation
import dev.klyves.pleos.gildongi.context.model.TripMotion
import dev.klyves.pleos.gildongi.context.model.TripSignal
import dev.klyves.pleos.gildongi.context.model.TripSnapshot
import dev.klyves.pleos.gildongi.context.model.TripTime
import dev.klyves.pleos.gildongi.output.navigation.GildongiNavigationState
import dev.klyves.pleos.gildongi.output.navigation.GildongiRecommendationNavigation
import dev.klyves.pleos.gildongi.output.policy.VehiclePresentation
import dev.klyves.pleos.kakaonavi.MapMarker
import dev.klyves.pleos.kakaonavi.NavigationDestination
import dev.klyves.pleos.kakaonavi.NavigationState
import dev.klyves.pleos.vehicle.SignalStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GildongiRecommendationOutputTest {
    @Test
    fun onlyFourCurrentCardsAndTheirPinsAreRetained() = withFixture { fixture ->
        repeat(5) { fixture.addPlace() }
        assertEquals(4, fixture.output.state.value.count)
        assertEquals(4, fixture.navigation.markers.size)
        val current = requireNotNull(fixture.output.state.value.current)
        fixture.output.act(
            RecommendationAction.SAVE,
            current.id,
            fixture.output.state.value.actionRevision,
        )
        assertEquals(1, fixture.memory.saved.size)
        assertTrue(fixture.output.state.value.saved)
    }

    @Test
    fun departingInvalidatesBothTheConfirmationAndQueuedCardActions() = withFixture { fixture ->
        fixture.addPlace()
        val current = requireNotNull(fixture.output.state.value.current)
        val revision = fixture.output.state.value.actionRevision
        fixture.output.act(RecommendationAction.SELECT, current.id, revision)
        val confirmation = requireNotNull(fixture.output.state.value.confirmation)
        fixture.parked = false
        fixture.trip = fixture.trip.copy(motion = TripMotion.MOVING)
        fixture.output.onPresentation(VehiclePresentation.MOVING)
        fixture.output.confirmDestination(confirmation.id)
        fixture.output.act(RecommendationAction.SAVE, current.id, revision)
        assertEquals(0, fixture.navigation.starts)
        assertTrue(fixture.memory.saved.isEmpty())
        assertTrue(fixture.navigation.markers.isEmpty())
        assertNull(fixture.output.state.value.confirmation)
    }

    @Test
    fun freshSignalsDoNotExtendTheOriginalPlaceExpiry() = withFixture { fixture ->
        fixture.addPlace()
        fixture.now = TripTime(70_001, 70_001)
        fixture.trip = fixture.trip.copy(location = fixture.location())
        fixture.output.onTripUpdated(fixture.trip)
        assertEquals(RecommendationStatus.EXPIRED, fixture.output.state.value.status)
        assertNull(fixture.output.state.value.current)
        assertTrue(fixture.navigation.markers.isEmpty())
    }

    @Test
    fun recreationRestoresOnlyUnroutedCards() = withFixture { fixture ->
        fixture.addPlace()
        fixture.output.clear(keepForRecreation = true)
        fixture.trip = fixture.trip.copy(session = 2)
        fixture.output.onTripUpdated(fixture.trip)
        assertNotNull(fixture.output.state.value.current)
        assertEquals(2L, fixture.output.state.value.current?.session?.collection)
        fixture.trip = fixture.trip.copy(
            navigation = fixture.trip.navigation.copy(routeRevision = 3),
        )
        fixture.output.onTripUpdated(fixture.trip)
        fixture.addPlace()
        fixture.output.clear(keepForRecreation = true)
        assertTrue(fixture.memory.cardsForRecreation.isEmpty())
    }

    private fun withFixture(block: (Fixture) -> Unit) = runBlocking {
        withContext(Dispatchers.Main) {
            val fixture = Fixture()
            try {
                block(fixture)
            } finally {
                fixture.scope.cancel()
            }
        }
    }

    private class Fixture {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        var now = TripTime(10_000, 10_000)
        var parked = true
        val memory = RecommendationMemory()
        val navigation = Navigation()
        var trip = TripSnapshot(
            TripJourney(JourneyEntryPhase.ACTIVE, "fixture", JourneyContext("여행 중", 1), 1, null),
            session = 1,
            collecting = true,
            location = location(),
            quality = mapOf(
                TripSignal.LOCATION to SignalStatus.AVAILABLE,
                TripSignal.UX_RESTRICTIONS to SignalStatus.AVAILABLE,
            ),
            motion = TripMotion.PARKED,
        )
        val output = GildongiRecommendationOutputController(
            scope, memory, { trip }, { parked }, navigation, { true }, {}, {}, {}, { false },
            { it.input.session == GildongiJourneySession.from(trip) },
            object : GildongiClock {
                override fun now() = this@Fixture.now
            },
        )

        fun location() = TripLocation(
            SignalStatus.AVAILABLE,
            TripFix(37.0, 127.0, 0.0, 0f, 1f, now.utcMillis, now.elapsedMillis),
        )

        fun addPlace() {
            val id = memory.nextId()
            val origin = PlacePoint(37.0, 127.0)
            val place = RecommendationPlace(
                "fixture:$id",
                "place $id",
                "address",
                origin,
                origin,
                "fixture:$id",
            )
            val input = GildongiAgentInput(
                id,
                requireNotNull(GildongiJourneySession.from(trip)),
                GildongiRequestSource.SCREEN,
                PlaceRequest.CAFE,
                trip,
                now,
            )
            output.accept(
                GildongiAgentResult(
                    input,
                    "fixture",
                    GildongiPreparedRecommendation(origin, null, GildongiTravelPolicy),
                    RecommendationResult(
                        RecommendationStatus.SELECTED,
                        VerifiedPlace(place, RoadEstimate(500, 60), null, PlaceRequest.CAFE),
                        now.elapsedMillis,
                    ),
                ),
            )
        }
    }

    private class Navigation : GildongiRecommendationNavigation {
        override val state = MutableStateFlow(
            GildongiNavigationState(
                journeyGeneration = 1,
                navigation = NavigationState(
                    NavigationState.Phase.READY, NavigationState.Error.NONE, null,
                    -1, -1, "", "", "", true, true,
                ),
            ),
        )
        var markers = emptyList<MapMarker>()
        var starts = 0
        override fun canNavigate() = true
        override fun showMarker(id: String) = Unit
        override fun setMarkers(markers: List<MapMarker>, selectedId: String?) {
            this.markers = markers
        }
        override fun setMarkerListener(listener: (String, Int) -> Unit) = Unit
        override fun navigate(
            destination: NavigationDestination,
            generation: Long,
            stillAllowed: () -> Boolean,
        ) {
            if (stillAllowed()) starts++
        }
    }
}
