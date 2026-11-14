package dev.klyves.pleos.gildongi.agent.runtime

import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.klyves.pleos.gildongi.agent.commute.GildongiCommutePolicy
import dev.klyves.pleos.gildongi.agent.contract.GildongiAgentInput
import dev.klyves.pleos.gildongi.agent.contract.GildongiJourneyPolicy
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
import dev.klyves.pleos.gildongi.agent.contract.JourneyRecommendationPlan
import dev.klyves.pleos.gildongi.agent.contract.PlacePoint
import dev.klyves.pleos.gildongi.agent.contract.PlaceRequest
import dev.klyves.pleos.gildongi.agent.contract.RecommendationPlace
import dev.klyves.pleos.gildongi.agent.contract.RecommendationPlaces
import dev.klyves.pleos.gildongi.agent.contract.RecommendationStatus
import dev.klyves.pleos.gildongi.agent.contract.RoadEstimate
import dev.klyves.pleos.gildongi.agent.travel.GildongiTravelPolicy
import dev.klyves.pleos.gildongi.context.journey.JourneyEntryState
import dev.klyves.pleos.gildongi.context.model.TripJourney
import dev.klyves.pleos.gildongi.context.model.TripSnapshot
import dev.klyves.pleos.gildongi.context.model.TripTime
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

// 범위: 실제 Travel·Commute 정책과 추천 엔진으로 후보 순서·상한·취소를 검사한다.
// Android 거리 계산은 사용하지만 장소·경로·모델은 고정 응답이며 실서비스 추천 품질을 뜻하지 않는다.
@RunWith(AndroidJUnit4::class)
class RecommendationCandidateSearchTest {
    private val origin = PlacePoint(35.991, 126.712)

    @Test
    fun recentPlacesDoNotOccupyTheFirstBatchWhenFreshPlacesAreAvailable() = runBlocking {
        val candidates = (0..3).map { place(it) }
        val fixture = Fixture(
            origin,
            mapOf(PlaceRequest.CAFE to candidates),
            recentPlaceIds = setOf(candidates[0].id),
        )
        val result = fixture.run()
        assertEquals(candidates[1], result.selected?.place)
        assertEquals(candidates.drop(1).map { it.approach }, fixture.routes.map { it.destination })
    }

    @Test
    fun aFreshVerifiedPlaceIsPreferredOverARepeatedShorterRoute() = runBlocking {
        val candidates = (0..1).map { place(it) }
        val fixture = Fixture(
            origin,
            mapOf(PlaceRequest.CAFE to candidates),
            recentPlaceIds = setOf(candidates[0].id),
        ) { query ->
            if (query.destination ==
                candidates[0].approach
            ) {
                RoadEstimate(10, 10)
            } else {
                RoadEstimate(500, 60)
            }
        }
        val result = fixture.run()
        assertEquals(candidates[1], result.selected?.place)
        assertEquals(1, fixture.selections.single().options.size)
    }

    @Test
    fun recentPlacesRemainEligibleWhenEveryFreshPlaceFailsValidation() = runBlocking {
        val candidates = (0..1).map { place(it) }
        val fixture = Fixture(
            origin,
            mapOf(PlaceRequest.CAFE to candidates),
            recentPlaceIds = setOf(candidates[0].id),
        ) { query ->
            if (query.destination ==
                candidates[0].approach
            ) {
                RoadEstimate(500, 60)
            } else {
                RoadEstimate(4_001, 60)
            }
        }
        assertEquals(candidates[0], fixture.run().selected?.place)
    }

    // 검증: 첫 세 후보가 경로 없음·거리 초과·시간 초과로 탈락하면 네 번째 검증 후보를 선택한다.
    @Test
    fun aFourthCandidateCanBeSelectedAfterThreeRejectedRoutes() = runBlocking {
        val candidates = (0..6).map { place(it) }
        val fixture = Fixture(origin, mapOf(PlaceRequest.CAFE to candidates)) { query ->
            when (query.destination) {
                candidates[1].approach -> RoadEstimate(4_001, 60)
                candidates[2].approach -> RoadEstimate(500, 601)
                candidates[3].approach -> RoadEstimate(700, 100)
                else -> null
            }
        }
        val result = fixture.run()
        assertEquals(RecommendationStatus.SELECTED, result.status)
        assertEquals(candidates[3], result.selected?.place)
        assertEquals(candidates.take(6).map { it.approach }, fixture.routes.map { it.destination })
        assertEquals(700, fixture.selections.single().options.single().meters)
        assertEquals(100, fixture.selections.single().options.single().seconds)
    }

    // 검증: 첫 묶음에서 검증 후보를 얻으면 추가 세 후보를 검사하지 않고 모델 선택도 한 번만 한다.
    @Test
    fun aSuccessfulFirstBatchDoesNotEvaluateMoreCandidates() = runBlocking {
        val candidates = (0..5).map { place(it) }
        val fixture = Fixture(origin, mapOf(PlaceRequest.CAFE to candidates))
        val result = fixture.run()
        assertEquals(RecommendationStatus.SELECTED, result.status)
        assertEquals(candidates.take(3).map { it.approach }, fixture.routes.map { it.destination })
        assertEquals(3, fixture.selections.single().options.size)
    }

    // 검증: 첫 묶음의 검증 후보에 Jev가 추천 없음을 반환해도 다음 후보나 다른 모델로 대체하지 않는다.
    @Test
    fun aModelNoPlaceDecisionDoesNotStartAnotherBatch() = runBlocking {
        val fixture = Fixture(
            origin,
            mapOf(PlaceRequest.CAFE to (0..5).map { place(it) }),
            choice = GildongiModelChoice("none", 1.0),
        )
        val result = fixture.run()
        assertEquals(RecommendationStatus.NO_PLACE, result.status)
        assertNull(result.selected)
        assertEquals(3, fixture.routes.size)
        assertEquals(1, fixture.selections.size)
    }

    // 검증: 추가 묶음도 탈락하면 일곱 번째 이후 후보와 모델을 호출하지 않고 추천 없음으로 끝난다.
    @Test
    fun rejectedCandidatesStayWithinTheSixCandidateLimit() = runBlocking {
        val candidates = (0..7).map { place(it) }
        val fixture = Fixture(origin, mapOf(PlaceRequest.CAFE to candidates)) { query ->
            RoadEstimate(500, 60).takeIf { query.destination == candidates[6].approach }
        }
        val result = fixture.run()
        assertEquals(RecommendationStatus.NO_PLACE, result.status)
        assertNull(result.selected)
        assertEquals(candidates.take(6).map { it.approach }, fixture.routes.map { it.destination })
        assertTrue(fixture.selections.isEmpty())
    }

    // 검증: 관광·행사·숙박 결과가 없어도 일반 여행의 카페·음식점 후보가 경로 검증과 Jev 선택에 도달한다.
    @Test
    fun contextualTravelCanSelectACafeOrRestaurantWithoutTourismResults() = runBlocking {
        for (kind in listOf(PlaceRequest.CAFE, PlaceRequest.RESTAURANT)) {
            val candidate = place(0)
            val fixture = Fixture(
                origin,
                mapOf(kind to listOf(candidate)),
                plan = GildongiTravelPolicy.plan("가족과 여행 중"),
            )
            val result = fixture.run()
            assertEquals(RecommendationStatus.SELECTED, result.status)
            assertEquals(kind, result.selected?.category)
            assertEquals(candidate, result.selected?.place)
            assertEquals(
                setOf(
                    PlaceRequest.ATTRACTION,
                    PlaceRequest.EVENT,
                    PlaceRequest.LODGING,
                    PlaceRequest.CAFE,
                    PlaceRequest.RESTAURANT,
                ),
                fixture.queries.map { it.kind }.toSet(),
            )
            assertEquals(true, fixture.selections.single().options.single().matchesContext)
        }
    }

    // 검증: 유형별 첫 후보를 먼저 검사하고 첫 묶음 실패 후 카페·음식점과 다음 행사 후보를 검사한다.
    @Test
    fun theSecondBatchRetainsCategoryDiversity() = runBlocking {
        val candidates = (0..5).map { place(it) }
        val fixture = Fixture(
            origin,
            mapOf(
                PlaceRequest.EVENT to listOf(candidates[0], candidates[5]),
                PlaceRequest.ATTRACTION to listOf(candidates[1]),
                PlaceRequest.LODGING to listOf(candidates[2]),
                PlaceRequest.CAFE to listOf(candidates[3]),
                PlaceRequest.RESTAURANT to listOf(candidates[4]),
            ),
            plan = GildongiTravelPolicy.plan("축제를 보러 여행 중"),
        ) { query ->
            RoadEstimate(700, 100).takeIf { query.destination == candidates[3].approach }
        }
        val result = fixture.run()
        assertEquals(PlaceRequest.CAFE, result.selected?.category)
        assertEquals(candidates.map { it.approach }, fixture.routes.map { it.destination })
        assertEquals(false, fixture.selections.single().options.single().matchesContext)
    }

    // 검증: 후보 수를 늘려도 중복 ID와 검색 반경 밖 장소를 경로 검증·선택에 넣지 않는다.
    @Test
    fun duplicateAndOutOfRadiusPlacesAreStillExcluded() = runBlocking {
        val first = place(0)
        val second = place(1)
        val outside = place(2, origin.copy(latitude = origin.latitude + 0.1))
        val fixture = Fixture(
            origin,
            mapOf(PlaceRequest.CAFE to listOf(first, first, outside, second)),
        ) { query ->
            RoadEstimate(500, 60).takeIf { query.destination == second.approach }
        }
        val result = fixture.run()
        assertEquals(second, result.selected?.place)
        assertEquals(listOf(first.approach, second.approach), fixture.routes.map { it.destination })
        assertEquals(1, fixture.selections.single().options.size)
    }

    // 검증: 출근의 추가 후보도 같은 비교 경로를 재사용하고 기존 500m·120초 우회 상한을 지킨다.
    @Test
    fun commuteUsesOneDirectRouteAndKeepsTheDetourLimitsForTheSecondBatch() = runBlocking {
        val destination = origin.copy(latitude = origin.latitude + 0.01)
        val candidates = (0..6).map { place(it, destination) }
        val fixture = Fixture(
            origin,
            mapOf(PlaceRequest.PARKING to candidates),
            policy = GildongiCommutePolicy,
            plan = GildongiCommutePolicy.plan(),
            destination = destination,
        ) { query ->
            when (query.via) {
                null -> RoadEstimate(10_000, 1_000)
                candidates[0].approach -> RoadEstimate(10_400, 1_121)
                candidates[3].approach -> RoadEstimate(10_400, 1_120)
                else -> RoadEstimate(10_501, 1_060)
            }
        }
        val result = fixture.run()
        assertEquals(RecommendationStatus.SELECTED, result.status)
        assertEquals(candidates[3], result.selected?.place)
        assertEquals(RoadEstimate(400, 120), result.selected?.detour)
        assertEquals(1, fixture.routes.count { it.via == null })
        assertEquals(candidates.take(6).map { it.approach }, fixture.routes.mapNotNull { it.via })
        assertTrue(fixture.routes.all { it.destination == destination })
        assertTrue(fixture.queries.all { it.center == destination && it.radiusMeters == 500 })
        assertEquals(400, fixture.selections.single().options.single().meters)
        assertEquals(120, fixture.selections.single().options.single().seconds)
    }

    // 검증: 추가 후보 경로 계산 중 취소하면 뒤의 후보와 모델을 호출하지 않는다.
    @Test
    fun cancellationDuringTheSecondBatchStopsRemainingWork() = runBlocking {
        val candidates = (0..5).map { place(it) }
        val entered = CompletableDeferred<Unit>()
        val fixture = Fixture(origin, mapOf(PlaceRequest.CAFE to candidates)) { query ->
            if (query.destination == candidates[3].approach) {
                entered.complete(Unit)
                awaitCancellation()
            }
            null
        }
        coroutineScope {
            val request = async { fixture.run() }
            withTimeout(3_000) { entered.await() }
            request.cancelAndJoin()
        }
        assertEquals(candidates.take(4).map { it.approach }, fixture.routes.map { it.destination })
        assertTrue(fixture.selections.isEmpty())
    }

    // 검증: 추가 묶음에서 응답이 멈춰도 경로 평가 전체 4.5초 예산으로 끝내며 새 예산을 주지 않는다.
    @Test
    fun theSecondBatchSharesTheExistingRouteDeadline() = runBlocking {
        val candidates = (0..5).map { place(it) }
        val fixture = Fixture(origin, mapOf(PlaceRequest.CAFE to candidates)) { query ->
            if (query.destination == candidates[3].approach) awaitCancellation()
            null
        }
        val result = withTimeout(6_500) { fixture.run() }
        assertEquals(RecommendationStatus.UNAVAILABLE, result.status)
        assertEquals(4, fixture.routes.size)
        assertTrue(fixture.selections.isEmpty())
    }

    private fun place(index: Int, center: PlacePoint = origin): RecommendationPlace {
        val point = center.copy(latitude = center.latitude + (index + 1) * 0.0001)
        return RecommendationPlace(
            "fixture:$index",
            "검증 장소 $index",
            "",
            point,
            point,
            "fixture:$index",
        )
    }

    // 범위: 준비된 입력을 엔진에 직접 전달한다. 실제 SDK·정차 준비·HTTP·지도 출력은 별도 계측 대상이다.
    private class Fixture(
        private val origin: PlacePoint,
        private val candidates: Map<PlaceRequest, List<RecommendationPlace>>,
        private val policy: GildongiJourneyPolicy = GildongiTravelPolicy,
        private val plan: JourneyRecommendationPlan? = null,
        private val destination: PlacePoint? = null,
        private val choice: GildongiModelChoice = GildongiModelChoice("p0", 1.0),
        private val recentPlaceIds: Set<String> = emptySet(),
        private val road: suspend (GildongiRouteQuery) -> RoadEstimate? = { RoadEstimate(500, 60) },
    ) {
        val queries = mutableListOf<GildongiPlaceQuery>()
        val routes = mutableListOf<GildongiRouteQuery>()
        val selections = mutableListOf<GildongiSelectionRequest>()
        private val places = object : RecommendationPlaces {
            override suspend fun search(query: GildongiPlaceQuery): List<RecommendationPlace> {
                queries += query
                return candidates[query.kind].orEmpty()
            }

            override suspend fun route(query: GildongiRouteQuery): RoadEstimate? {
                routes += query
                return road(query)
            }
        }
        private val models = object : GildongiRecommendationModelProvider {
            override suspend fun load() = object : GildongiRecommendationModelSession {
                override val hasClaude = false
                override suspend fun selectLookup(request: GildongiLookupRequest): PlaceRequest? =
                    error("These requests do not use Claude")

                override suspend fun select(
                    request: GildongiSelectionRequest,
                ): GildongiModelChoice {
                    selections += request
                    return choice
                }
            }
        }

        suspend fun run() =
            RecommendationEngine(places, models, SystemClock::elapsedRealtime).execute(
                GildongiAgentInput(
                    1,
                    GildongiJourneySession("fixture", 1, 1, null),
                    GildongiRequestSource.SCREEN,
                    if (plan == null) PlaceRequest.CAFE else PlaceRequest.CONTEXTUAL,
                    TripSnapshot(
                        TripJourney.from(JourneyEntryState().openSituation("검증 이동", 1, "fixture")),
                    ),
                    TripTime(SystemClock.elapsedRealtime(), System.currentTimeMillis()),
                    recentPlaceIds = recentPlaceIds,
                ),
                GildongiPreparedRecommendation(origin, destination, policy, plan),
            )
    }
}
