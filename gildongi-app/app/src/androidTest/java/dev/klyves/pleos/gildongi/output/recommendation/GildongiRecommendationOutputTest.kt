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
import dev.klyves.pleos.gildongi.context.model.TripDestination
import dev.klyves.pleos.gildongi.context.model.TripFix
import dev.klyves.pleos.gildongi.context.model.TripJourney
import dev.klyves.pleos.gildongi.context.model.TripLocation
import dev.klyves.pleos.gildongi.context.model.TripMotion
import dev.klyves.pleos.gildongi.context.model.TripNavigation
import dev.klyves.pleos.gildongi.context.model.TripRouteProgress
import dev.klyves.pleos.gildongi.context.model.TripSignal
import dev.klyves.pleos.gildongi.context.model.TripSnapshot
import dev.klyves.pleos.gildongi.context.model.TripTime
import dev.klyves.pleos.gildongi.output.navigation.GildongiNavigationState
import dev.klyves.pleos.gildongi.output.navigation.GildongiRecommendationNavigation
import dev.klyves.pleos.gildongi.output.policy.VehiclePresentation
import dev.klyves.pleos.gildongi.output.speech.RecommendationVoiceReply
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
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

// 범위: 실제 출력 Controller를 메인 스레드에서 호출한다.
// 여정·정차 여부·시계·추천 결과·지도 포트를 직접 주입하며 SDK 수집·Runner·화면·TTS 연결은 검증하지 않는다.
@RunWith(AndroidJUnit4::class)
class GildongiRecommendationOutputTest {
    @Test
    fun automaticCardsSpeakOncePerConsecutivePlaceAndRememberTheirIds() = withFixture { fixture ->
        fixture.addPlace("a", source = GildongiRequestSource.AUTOMATIC)
        fixture.addPlace("a", source = GildongiRequestSource.AUTOMATIC)
        fixture.addPlace("b", source = GildongiRequestSource.AUTOMATIC)
        assertEquals(2, fixture.replies.size)
        assertTrue(fixture.replies.all { it.automatic })
        assertEquals(
            setOf("a", "b"),
            fixture.memory.recentPlaceIds(GildongiJourneySession.from(fixture.trip)!!, null),
        )
        fixture.addPlace("b", source = GildongiRequestSource.GLEO)
        assertEquals(3, fixture.replies.size)
        assertEquals(false, fixture.replies.last().automatic)
    }

    // 검증: ETA 갱신 공백만으로 검증된 카드를 지우지 않으며, 목적지 변경·안내 종료는 무효화한다.
    @Test
    fun commuteCardSurvivesAnEtaGapButNotAChangedOrStoppedDestination() = withFixture { fixture ->
        val goal = TripDestination("confirmed", 37.1, 127.1)
        fixture.trip = fixture.trip.copy(
            navigation = TripNavigation(
                status = SignalStatus.AVAILABLE,
                routeRevision = 1,
                destination = goal,
                guiding = true,
                progress = TripRouteProgress(1, 1_000, 300, 10_000, 10_000),
            ),
        )
        val entry = fixture.addPlace(destination = PlacePoint(goal.latitude, goal.longitude))
        fixture.trip = fixture.trip.copy(navigation = fixture.trip.navigation.copy(progress = null))
        fixture.output.onTripUpdated(fixture.trip)
        assertEquals(entry.id, fixture.output.state.value.current?.id)
        fixture.trip = fixture.trip.copy(
            navigation = fixture.trip.navigation.copy(destination = goal.copy(latitude = 37.2)),
        )
        fixture.output.onTripUpdated(fixture.trip)
        assertNull(fixture.output.state.value.current)
        fixture.trip =
            fixture.trip.copy(navigation = fixture.trip.navigation.copy(destination = goal))
        fixture.addPlace(destination = PlacePoint(goal.latitude, goal.longitude))
        fixture.trip = fixture.trip.copy(navigation = fixture.trip.navigation.copy(guiding = false))
        fixture.output.onTripUpdated(fixture.trip)
        assertNull(fixture.output.state.value.current)
    }

    // 검증: 다섯 장소 중 첫 카드·핀만 제거되고 남은 네 카드와 핀의 장소 ID·카드 번호가 일치한다.
    // 현재 카드 저장 시 같은 장소가 저장 메모리에 들어가고 저장 표시가 갱신된다.
    @Test
    fun onlyFourCurrentCardsAndTheirPinsAreRetained() = withFixture { fixture ->
        val entries = List(5) { fixture.addPlace() }
        assertEquals(4, fixture.output.state.value.count)
        assertEquals(4, fixture.navigation.markers.size)
        val retained = entries.drop(1).associate { entry -> entry.id to place(entry).providerId }
        assertEquals(
            retained,
            fixture.navigation.markers.associate { marker -> marker.revision to marker.id },
        )
        val visited = linkedMapOf<Long, String?>()
        repeat(4) {
            val entry = requireNotNull(fixture.output.state.value.current)
            visited[entry.id] = place(entry).providerId
            fixture.act(RecommendationAction.NEXT)
        }
        assertEquals(retained, visited)
        val current = requireNotNull(fixture.output.state.value.current)
        fixture.act(RecommendationAction.SAVE)
        assertEquals(1, fixture.memory.saved.size)
        assertEquals(place(current).id, fixture.memory.saved.values.single().id)
        assertTrue(fixture.output.state.value.saved)
    }

    // 검증: 같은 장소를 다시 추천하면 기존 카드·핀을 최신 카드로 대체하고 저장 동작을 반복해도 한 건만 유지한다.
    @Test
    fun repeatedPlaceReplacesItsCardAndPinWithoutDuplicatingSavedMemory() = withFixture { fixture ->
        fixture.addPlace("same-place")
        fixture.act(RecommendationAction.SAVE)
        fixture.addPlace("another-place")
        val latest = fixture.addPlace("same-place")
        assertEquals(2, fixture.output.state.value.count)
        val same = fixture.navigation.markers.filter { it.id == "same-place" }
        assertEquals(1, same.size)
        assertEquals(latest.id, same.single().revision)
        assertEquals(latest, fixture.output.state.value.current)
        assertTrue(fixture.output.state.value.saved)
        fixture.act(RecommendationAction.SAVE)
        assertEquals(setOf("same-place"), fixture.memory.saved.keys)
    }

    // 검증: 출력의 저장 동작으로 21개 장소를 저장하면 가장 오래된 한 건만 제거하고 최근 20건의 순서를 유지한다.
    @Test
    fun savingTwentyOneDistinctPlacesEvictsOnlyTheOldestSavedPlace() = withFixture { fixture ->
        val ids = List(21) {
            val entry = fixture.addPlace()
            fixture.act(RecommendationAction.SAVE)
            place(entry).id
        }
        assertEquals(ids.drop(1), fixture.memory.saved.keys.toList())
        fixture.act(RecommendationAction.SAVE)
        assertEquals(ids.drop(1), fixture.memory.saved.keys.toList())
    }

    // 검증: 목적지 확인을 연 뒤 주행 상태로 바꾸면 이전 확인·저장 동작을 거절하고 핀과 확인 상태를 지운다.
    // 범위: 정차/주행 값을 직접 바꾼다. 실제 차량 콜백 전달이나 확인 성공 뒤 Kakao 안내 시작 콜백은 확인하지 않는다.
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

    // 검증: 조회 후 60초를 넘긴 시각에 새 위치로 갱신해도 장소 카드가 연장되지 않고 만료되어 핀도 제거된다.
    // 범위: 시계를 바꾸고 onTripUpdated를 직접 호출하므로 타이머만으로 자동 만료되는 경로는 확인하지 않는다.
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

    // 검증: 이전 Controller·코루틴을 종료하고 새 Controller·지도 포트에서 공유 메모리의 경로 없는 카드를 복원한다.
    // 경로가 있는 카드는 새 인스턴스에 복원하지 않는다. Activity·프로세스 수명 자체는 이 항목에서 재현하지 않는다.
    @Test
    fun recreationRestoresOnlyUnroutedCards() = withFixture { fixture ->
        val entry = fixture.addPlace()
        val oldOutput = fixture.output
        val oldNavigation = fixture.navigation
        fixture.recreateOutput()
        assertNotSame(oldOutput, fixture.output)
        assertNotSame(oldNavigation, fixture.navigation)
        assertNull(oldOutput.state.value.current)
        assertTrue(oldNavigation.markers.isEmpty())
        assertNull(fixture.output.state.value.current)
        fixture.trip = fixture.trip.copy(session = 2)
        fixture.output.onTripUpdated(fixture.trip)
        assertNotNull(fixture.output.state.value.current)
        assertEquals(entry.id, fixture.output.state.value.current?.id)
        assertEquals(2L, fixture.output.state.value.current?.session?.collection)
        assertEquals(entry.id, fixture.navigation.markers.single().revision)
        assertTrue(fixture.memory.cardsForRecreation.isEmpty())
        fixture.trip = fixture.trip.copy(
            navigation = fixture.trip.navigation.copy(routeRevision = 3),
        )
        fixture.output.onTripUpdated(fixture.trip)
        fixture.addPlace()
        fixture.recreateOutput()
        fixture.output.onTripUpdated(fixture.trip)
        assertTrue(fixture.memory.cardsForRecreation.isEmpty())
        assertNull(fixture.output.state.value.current)
        assertTrue(fixture.navigation.markers.isEmpty())
    }

    private fun place(entry: RecommendationCardEntry) = (entry.card as RecommendationCard.Place)
        .place.place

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
        var scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        var now = TripTime(10_000, 10_000)
        var parked = true
        val memory = RecommendationMemory()
        val replies = mutableListOf<RecommendationVoiceReply>()
        var navigation = Navigation()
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
        var output = createOutput()

        private fun createOutput() = GildongiRecommendationOutputController(
            // 범위: 음성 허용은 true, 실행 중 여부는 false로 고정하고 결과 유효성은 세션 일치만 검사한다.
            scope, memory, {
                trip
            }, { parked }, navigation, { true }, {}, replies::add, {}, { false },
            { it.input.session == GildongiJourneySession.from(trip) },
            object : GildongiClock {
                override fun now() = this@Fixture.now
            },
        )

        fun recreateOutput() {
            output.clear(keepForRecreation = true)
            scope.cancel()
            scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
            navigation = Navigation()
            output = createOutput()
        }

        fun act(action: RecommendationAction) {
            val state = output.state.value
            output.act(action, requireNotNull(state.current).id, state.actionRevision)
        }

        fun location() = TripLocation(
            SignalStatus.AVAILABLE,
            TripFix(37.0, 127.0, 0.0, 0f, 1f, now.utcMillis, now.elapsedMillis),
        )

        // 범위: 장소 조회·경로 검증·모델 선택 없이 이미 검증된 장소 결과를 만들어 출력에 전달한다.
        fun addPlace(
            placeId: String? = null,
            destination: PlacePoint? = null,
            source: GildongiRequestSource = GildongiRequestSource.SCREEN,
        ): RecommendationCardEntry {
            val id = memory.nextId()
            val identity = placeId ?: "fixture:$id"
            val origin = PlacePoint(37.0, 127.0)
            val place = RecommendationPlace(
                identity,
                "place $id",
                "address",
                origin,
                origin,
                identity,
            )
            val input = GildongiAgentInput(
                id,
                requireNotNull(GildongiJourneySession.from(trip)),
                source,
                PlaceRequest.CAFE,
                trip,
                now,
            )
            output.accept(
                GildongiAgentResult(
                    input,
                    "fixture",
                    GildongiPreparedRecommendation(origin, destination, GildongiTravelPolicy),
                    RecommendationResult(
                        RecommendationStatus.SELECTED,
                        VerifiedPlace(place, RoadEstimate(500, 60), null, PlaceRequest.CAFE),
                        now.elapsedMillis,
                    ),
                ),
            )
            return requireNotNull(output.state.value.current)
        }
    }

    // 범위: 지도 준비 상태를 고정하고 요청 횟수만 센다. 핀 선택 listener와 SDK 안내 시작/실패 콜백은 제공하지 않는다.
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
