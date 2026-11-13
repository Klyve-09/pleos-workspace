package dev.klyves.pleos.gildongi.agent.runtime

import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.klyves.pleos.gildongi.agent.contract.GildongiAgentInput
import dev.klyves.pleos.gildongi.agent.contract.GildongiAgentResult
import dev.klyves.pleos.gildongi.agent.contract.GildongiClock
import dev.klyves.pleos.gildongi.agent.contract.GildongiJourneySession
import dev.klyves.pleos.gildongi.agent.contract.GildongiLookupRequest
import dev.klyves.pleos.gildongi.agent.contract.GildongiModelChoice
import dev.klyves.pleos.gildongi.agent.contract.GildongiPlaceQuery
import dev.klyves.pleos.gildongi.agent.contract.GildongiPreparedRecommendation
import dev.klyves.pleos.gildongi.agent.contract.GildongiRecommendationModelProvider
import dev.klyves.pleos.gildongi.agent.contract.GildongiRecommendationModelSession
import dev.klyves.pleos.gildongi.agent.contract.GildongiRequestSource
import dev.klyves.pleos.gildongi.agent.contract.GildongiRouteQuery
import dev.klyves.pleos.gildongi.agent.contract.GildongiSelectionRequest
import dev.klyves.pleos.gildongi.agent.contract.PlacePoint
import dev.klyves.pleos.gildongi.agent.contract.PlaceRequest
import dev.klyves.pleos.gildongi.agent.contract.RecommendationPlace
import dev.klyves.pleos.gildongi.agent.contract.RecommendationPlaces
import dev.klyves.pleos.gildongi.agent.contract.RecommendationProviderError
import dev.klyves.pleos.gildongi.agent.contract.RecommendationResult
import dev.klyves.pleos.gildongi.agent.contract.RecommendationStatus
import dev.klyves.pleos.gildongi.agent.contract.RoadEstimate
import dev.klyves.pleos.gildongi.agent.routing.GildongiJourneyRouter
import dev.klyves.pleos.gildongi.agent.travel.GildongiTravelAgent
import dev.klyves.pleos.gildongi.agent.travel.GildongiTravelPolicy
import dev.klyves.pleos.gildongi.app.recommendation.GildongiRecommendationReadiness
import dev.klyves.pleos.gildongi.app.recommendation.GildongiRecommendationRunner
import dev.klyves.pleos.gildongi.context.engine.TripContextEngine
import dev.klyves.pleos.gildongi.context.journey.JourneyEntryState
import dev.klyves.pleos.gildongi.context.model.TripFix
import dev.klyves.pleos.gildongi.context.model.TripInput
import dev.klyves.pleos.gildongi.context.model.TripJourney
import dev.klyves.pleos.gildongi.context.model.TripLocation
import dev.klyves.pleos.gildongi.context.model.TripTime
import dev.klyves.pleos.gildongi.input.command.RecommendationStart
import dev.klyves.pleos.vehicle.SignalStatus
import dev.klyves.pleos.vehicle.VehicleGear
import dev.klyves.pleos.vehicle.VehicleSignal
import dev.klyves.pleos.vehicle.VehicleSnapshot
import dev.klyves.pleos.vehicle.VehicleUxRestrictions
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith

// 범위: 실제 엔진·선택 정책·Runner의 결과와 오류 분류를 검사한다. 공급자 포트를 고정해 외부 서버·키 없이 재현한다.
// Android 거리 계산·로그를 사용하므로 계측으로 실행하며, 실제 공급자 HTTP 계약은 어댑터 테스트에서 검사한다.
@RunWith(AndroidJUnit4::class)
class RecommendationEngineFlowTest {
    // 검증: 짧은 휴식은 Claude 조회 유형 선택 → 해당 유형 장소 조회 → 경로 검증 → Jev 선택을 각 한 번 실행한다.
    @Test
    fun shortBreakSelectsLookupBeforeSearchingAndVerifiesTheRouteBeforeChoosing() = runBlocking {
        val fixture = Fixture()
        val result = fixture.run()
        assertEquals(listOf("load", "lookup", "search:CAFE", "route", "select:CAFE"), fixture.calls)
        assertEquals(RecommendationStatus.SELECTED, result.status)
        assertEquals(fixture.place, result.selected?.place)
        assertEquals(PlaceRequest.CAFE, result.selected?.category)
    }

    // 검증: Claude가 유형을 선택하지 못하면 판단 보류로 끝나며 장소 조회·경로 계산·Jev 선택을 실행하지 않는다.
    @Test
    fun missingLookupChoiceStopsBeforeAnyPlaceRequest() = runBlocking {
        val fixture = Fixture(lookup = null)
        val result = fixture.run()
        assertEquals(listOf("load", "lookup"), fixture.calls)
        assertEquals(RecommendationStatus.DEFERRED, result.status)
        assertNull(result.selected)
    }

    // 검증: 조회한 장소의 경로가 검증되지 않으면 추천 없음으로 끝나며 해당 후보를 Jev에 넘기지 않는다.
    @Test
    fun unverifiedRouteNeverReachesModelSelection() = runBlocking {
        val fixture = Fixture(road = null)
        val result = fixture.run()
        assertEquals(listOf("load", "lookup", "search:CAFE", "route"), fixture.calls)
        assertEquals(RecommendationStatus.NO_PLACE, result.status)
        assertNull(result.selected)
    }

    // 검증: 명시적 판단 보류·낮은 확신도·미등록 후보 ID는 실제 선택 정책을 거쳐 DEFERRED로 전달되며 통신 오류로 바뀌지 않는다.
    @Test
    fun deferredLowConfidenceAndUnknownChoicesRemainDeferredThroughTheRunner() = runBlocking {
        for (choice in listOf(
            GildongiModelChoice("defer", 1.0),
            GildongiModelChoice("p0", 0.69),
            GildongiModelChoice("p9", 1.0),
        )) {
            val fixture = Fixture(choice = choice)
            val result = fixture.runThroughRunner()
            assertEquals("choice=$choice", RecommendationStatus.DEFERRED, result.status)
            assertNull(result.selected)
            assertEquals(
                listOf("load", "lookup", "search:CAFE", "route", "select:CAFE"),
                fixture.calls,
            )
        }
    }

    // 검증: Jev의 유효한 none 선택은 후보를 임의 대체하지 않고 NO_PLACE로 전달하며 판단 보류·통신 오류와 구분한다.
    @Test
    fun explicitNoPlaceChoiceRemainsNoPlaceThroughTheRunner() = runBlocking {
        val fixture = Fixture(choice = GildongiModelChoice("none", 1.0))
        val result = fixture.runThroughRunner()
        assertEquals(RecommendationStatus.NO_PLACE, result.status)
        assertNull(result.selected)
        assertEquals(listOf("load", "lookup", "search:CAFE", "route", "select:CAFE"), fixture.calls)
    }

    // 검증: 모델 설정이 없으면 NEEDS_KEY로 끝나며 Claude·장소 조회·경로 검증·Jev 선택을 시작하지 않는다.
    @Test
    fun missingModelConfigurationRequestsAKeyBeforeAnyLookup() = runBlocking {
        val fixture = Fixture(modelAvailable = false)
        val result = fixture.runThroughRunner()
        assertEquals(RecommendationStatus.NEEDS_KEY, result.status)
        assertNull(result.selected)
        assertEquals(listOf("load"), fixture.calls)
    }

    // 검증: 장소 공급자 예외는 엔진에서 정상적인 추천 없음·판단 보류로 삼키지 않고 같은 예외를 실행 계층으로 전달한다.
    @Test
    fun lookupFailureEscapesTheEngineBeforeRouteValidationAndSelection() = runBlocking {
        val failure = RecommendationProviderError("fixture_places", 503)
        val fixture = Fixture(searchFailure = failure)
        val actual = runCatching { fixture.run() }.exceptionOrNull()
        assertSame(failure, actual)
        assertEquals(listOf("load", "lookup", "search:CAFE"), fixture.calls)
    }

    // 검증: 실제 Runner가 엔진의 조회 오류를 받으면 일반 오류는 UNAVAILABLE, 401·403은 NEEDS_KEY로 분류한다.
    // 범위: HTTP 대신 공급자 계약의 예외를 주입한다. 서버 응답·인증 헤더·네트워크 단절은 별도 어댑터·실서비스 검증이다.
    @Test
    fun runnerSeparatesProviderUnavailabilityFromAuthenticationFailures() = runBlocking {
        for ((code, expected) in listOf(
            null to RecommendationStatus.UNAVAILABLE,
            503 to RecommendationStatus.UNAVAILABLE,
            401 to RecommendationStatus.NEEDS_KEY,
            403 to RecommendationStatus.NEEDS_KEY,
        )) {
            val fixture = Fixture(
                searchFailure = RecommendationProviderError("fixture_places", code),
            )
            val result = fixture.runThroughRunner()
            assertEquals("provider code=$code", expected, result.status)
            assertNull(result.selected)
            assertEquals(listOf("load", "lookup", "search:CAFE"), fixture.calls)
        }
    }

    private class Fixture(
        private val lookup: PlaceRequest? = PlaceRequest.CAFE,
        private val road: RoadEstimate? = RoadEstimate(500, 60),
        private val choice: GildongiModelChoice = GildongiModelChoice("p0", 1.0),
        private val modelAvailable: Boolean = true,
        private val searchFailure: RecommendationProviderError? = null,
    ) {
        val calls = mutableListOf<String>()
        val origin = PlacePoint(35.991, 126.712)
        val place =
            RecommendationPlace(
                "fixture:cafe",
                "검증용 카페",
                "군산시 해망로 1",
                origin,
                origin,
                "fixture:cafe",
            )
        private val places = object : RecommendationPlaces {
            override suspend fun search(query: GildongiPlaceQuery): List<RecommendationPlace> {
                calls += "search:${query.kind}"
                assertEquals(GildongiTravelPolicy.query(PlaceRequest.CAFE, origin), query)
                searchFailure?.let { throw it }
                return listOf(place)
            }

            override suspend fun route(query: GildongiRouteQuery): RoadEstimate? {
                calls += "route"
                assertEquals(origin, query.origin)
                assertEquals(place.approach, query.destination)
                assertNull(query.via)
                assertEquals(GildongiTravelPolicy.routeValidation, query.validation)
                return road
            }
        }
        private val models = object : GildongiRecommendationModelProvider {
            override suspend fun load(): GildongiRecommendationModelSession? {
                calls += "load"
                if (!modelAvailable) return null
                return object : GildongiRecommendationModelSession {
                    override val hasClaude = true
                    override suspend fun selectLookup(
                        request: GildongiLookupRequest,
                    ): PlaceRequest? {
                        calls += "lookup"
                        assertEquals(
                            listOf(
                                PlaceRequest.CAFE,
                                PlaceRequest.RESTAURANT,
                                PlaceRequest.ATTRACTION,
                            ),
                            request.kinds,
                        )
                        return lookup
                    }

                    override suspend fun select(
                        request: GildongiSelectionRequest,
                    ): GildongiModelChoice {
                        calls += "select:${request.kind}"
                        val option = request.options.single()
                        assertEquals("p0", option.id)
                        assertEquals(requireNotNull(road).meters, option.meters)
                        assertEquals(road.seconds, option.seconds)
                        return choice
                    }
                }
            }
        }

        private val time = TripTime(10_000, 10_000)
        private val journey = TripJourney.from(
            JourneyEntryState().openSituation("여행 중", 1, "fixture"),
        )
        private val context = TripContextEngine(journey).also { engine ->
            val session = engine.start(journey, time)
            engine.submit(
                session,
                TripInput.Vehicle(
                    VehicleSnapshot(
                        speedMetersPerSecond = VehicleSignal.received(0f, time.elapsedMillis),
                        gear = VehicleSignal.received(VehicleGear.PARK, time.elapsedMillis),
                        uxRestrictions = VehicleSignal.received(
                            VehicleUxRestrictions(false, 0),
                            time.elapsedMillis,
                        ),
                    ),
                ),
                time,
            )
            engine.submit(
                session,
                TripInput.Location(
                    TripLocation(
                        SignalStatus.AVAILABLE,
                        TripFix(
                            origin.latitude,
                            origin.longitude,
                            0.0,
                            0f,
                            1f,
                            time.utcMillis,
                            time.elapsedMillis,
                        ),
                    ),
                ),
                time,
            )
        }
        private val engine = RecommendationEngine(places, models) { time.elapsedMillis }

        // 범위: 엔진 직접 검사는 준비된 입력을 전달하며, Runner 경유 검사는 실제 Agent의 prepare까지 실행한다.
        suspend fun run() = engine.execute(
            GildongiAgentInput(
                1,
                requireNotNull(GildongiJourneySession.from(context.state.value.snapshot)),
                GildongiRequestSource.SCREEN,
                PlaceRequest.SHORT_BREAK,
                context.state.value.snapshot,
                time,
            ),
            GildongiPreparedRecommendation(origin, null, GildongiTravelPolicy),
        )

        // 범위: 차량·위치 관측은 직접 넣되 Context Engine이 품질·정차 상태를 계산한다. 실제 SDK·지도 준비는 재현하지 않는다.
        suspend fun runThroughRunner(): RecommendationResult = coroutineScope {
            val completed = CompletableDeferred<GildongiAgentResult>()
            val statuses = mutableListOf<RecommendationStatus>()
            val runner = GildongiRecommendationRunner(
                this,
                { context.state.value },
                {
                    GildongiRecommendationReadiness(parked = true, sdkReady = true, mapReady = true)
                },
                object : GildongiClock {
                    override fun now() = time
                },
                { 1L },
                GildongiJourneyRouter(listOf(GildongiTravelAgent(engine))),
                statuses::add,
                { completed.complete(it) },
            )
            assertEquals(
                RecommendationStart.STARTED,
                runner.start(PlaceRequest.SHORT_BREAK, 1, GildongiRequestSource.SCREEN),
            )
            val result = withTimeout(5_000) { completed.await() }
            assertEquals(listOf(RecommendationStatus.SEARCHING), statuses)
            assertEquals("travel", result.agentId)
            result.result
        }
    }
}
