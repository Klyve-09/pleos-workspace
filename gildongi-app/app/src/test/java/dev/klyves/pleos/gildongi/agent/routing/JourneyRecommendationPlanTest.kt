package dev.klyves.pleos.gildongi.agent.routing

import dev.klyves.pleos.gildongi.agent.commute.GildongiCommuteAgent
import dev.klyves.pleos.gildongi.agent.contract.GildongiAgentExecutor
import dev.klyves.pleos.gildongi.agent.contract.GildongiAgentInput
import dev.klyves.pleos.gildongi.agent.contract.GildongiJourneySession
import dev.klyves.pleos.gildongi.agent.contract.GildongiPreparedRecommendation
import dev.klyves.pleos.gildongi.agent.contract.GildongiRequestSource
import dev.klyves.pleos.gildongi.agent.contract.JourneyRecommendationPlan
import dev.klyves.pleos.gildongi.agent.contract.PlaceRequest
import dev.klyves.pleos.gildongi.agent.contract.RecommendationResult
import dev.klyves.pleos.gildongi.agent.travel.GildongiTravelAgent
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
import dev.klyves.pleos.vehicle.SignalStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 범위: 실제 Router와 Travel·Commute Agent의 준비 단계를 호출한다. 위치·안내는 고정 상태이며 조회·경로 계산·모델 선택은 실행하지 않는다.
class JourneyRecommendationPlanTest {
    // 검증: 1박 2일 여행은 숙박을 우선하며 관광명소·행사·카페·음식점도 조회한다.
    @Test
    fun overnightTravelPrefersLodgingAndAlsoLooksForAttractionsAndEvents() {
        val plan = plan("가족과 군산으로 1박 2일 여행 중")
        assertEquals(
            listOf(
                PlaceRequest.LODGING,
                PlaceRequest.ATTRACTION,
                PlaceRequest.EVENT,
                PlaceRequest.CAFE,
                PlaceRequest.RESTAURANT,
            ),
            plan.categories,
        )
        assertEquals(setOf(PlaceRequest.LODGING), plan.preferred)
    }

    // 검증: 당일치기·숙소 제외·공연 요청 문장에서 행사를 우선하며 숙박을 조회 계획에서 제외한다.
    @Test
    fun dayTripPrefersTheRequestedEventAndSkipsLodging() {
        val plan = plan("서울로 당일치기, 숙소 없이 공연을 보러 가는 중")
        assertEquals(
            listOf(
                PlaceRequest.EVENT,
                PlaceRequest.ATTRACTION,
                PlaceRequest.CAFE,
                PlaceRequest.RESTAURANT,
            ),
            plan.categories,
        )
        assertEquals(setOf(PlaceRequest.EVENT), plan.preferred)
    }

    // 검증: 출근 문장은 주차장·편의점 계획을, 퇴근과 여행이 함께 있는 문장은 여행 계획을 선택한다.
    @Test
    fun commuteUsesDestinationCategoriesUnlessTravelIsExpressed() {
        val commute = plan("안양으로 출근 중")
        assertTrue(commute.commute)
        assertEquals(listOf(PlaceRequest.PARKING, PlaceRequest.CONVENIENCE), commute.categories)
        assertEquals(commute.categories.toSet(), commute.preferred)
        val trip = plan("퇴근하고 군산으로 여행 중")
        assertFalse(trip.commute)
        assertEquals(
            setOf(
                PlaceRequest.ATTRACTION,
                PlaceRequest.EVENT,
                PlaceRequest.CAFE,
                PlaceRequest.RESTAURANT,
            ),
            trip.preferred,
        )
    }

    // 검증: 퇴근 문장에 박물관 방문이 명시되면 출근보다 여행 Agent를 우선하고 관광명소를 선호한다.
    @Test
    fun anExplicitAttractionOverridesTheCommuteCue() {
        val plan = plan("퇴근하면서 박물관을 구경하러 가는 중")
        assertFalse(plan.commute)
        assertEquals(setOf(PlaceRequest.ATTRACTION), plan.preferred)
    }

    // 검증: 숙소 제외 표현만으로 여행 Agent를 선택하지 않고 출근의 주차장·편의점 계획을 유지한다.
    @Test
    fun excludedLodgingDoesNotTurnACommuteIntoTravel() {
        val plan = plan("숙소 없이 출근 중")
        assertTrue(plan.commute)
        assertEquals(listOf(PlaceRequest.PARKING, PlaceRequest.CONVENIENCE), plan.categories)
    }

    // 검증: 구체적인 관심 유형이 없는 여행도 카페·음식점을 우선 유형으로 조회하고 숙박은 뒤에 둔다.
    @Test
    fun generalTravelIncludesCafesAndRestaurantsBeforeLodging() {
        val plan = plan("가족과 여행 중")
        assertEquals(
            listOf(
                PlaceRequest.ATTRACTION,
                PlaceRequest.EVENT,
                PlaceRequest.CAFE,
                PlaceRequest.RESTAURANT,
                PlaceRequest.LODGING,
            ),
            plan.categories,
        )
        assertEquals(plan.categories.dropLast(1).toSet(), plan.preferred)
    }

    // 검증: 여행 중 커피·식사 요청은 해당 유형을 가장 먼저 조회하며 다른 유형은 선호로 오인하지 않는다.
    @Test
    fun travelPrefersAnExplicitCafeOrRestaurant() {
        for ((text, kind) in listOf(
            "여행 중 커피 마실 카페를 찾고 있어" to PlaceRequest.CAFE,
            "여행 중 식사할 식당을 찾고 있어" to PlaceRequest.RESTAURANT,
        )) {
            val plan = plan(text)
            assertEquals(text, kind, plan.categories.first())
            assertEquals(text, setOf(kind), plan.preferred)
        }
    }

    // 검증: 한국어·영어의 명시적 카페·음식점 제외와 당일치기 숙박 제외를 함께 유지한다.
    @Test
    fun excludedCafeAndRestaurantKindsAreNeverAddedBack() {
        for (text in listOf(
            "당일치기 여행 중 카페 제외, 음식점 없이 구경",
            "day trip, skip coffee, no restaurants, sightseeing",
        )) {
            val plan = plan(text)
            assertEquals(
                text,
                listOf(PlaceRequest.ATTRACTION, PlaceRequest.EVENT),
                plan.categories,
            )
            assertEquals(text, setOf(PlaceRequest.ATTRACTION), plan.preferred)
        }
    }

    // 검증: 출퇴근 문장의 커피·식사 언급은 여행 Agent 선택 근거로 사용하지 않는다.
    @Test
    fun cafeAndRestaurantMentionsDoNotOverrideACommute() {
        for (text in listOf("커피 마시고 출근 중", "맛집에서 식사하고 퇴근 중")) {
            val plan = plan(text)
            assertTrue(text, plan.commute)
            assertEquals(
                text,
                listOf(PlaceRequest.PARKING, PlaceRequest.CONVENIENCE),
                plan.categories,
            )
        }
    }

    // 검증: 모든 유형을 명시적으로 제외한 여행에는 대체 유형을 임의로 다시 넣지 않는다.
    @Test
    fun excludingEveryTravelKindLeavesNoLookupPlan() {
        val plan = plan("여행 중 관광 제외, 행사 제외, 숙소 제외, 카페 제외, 식당 제외")
        assertTrue(plan.categories.isEmpty())
        assertTrue(plan.preferred.isEmpty())
    }

    private fun plan(text: String): JourneyRecommendationPlan {
        val snapshot = TripSnapshot(
            TripJourney(JourneyEntryPhase.ACTIVE, "fixture", JourneyContext(text, 1), 1, null),
            session = 1,
            collecting = true,
            location = TripLocation(
                SignalStatus.AVAILABLE,
                TripFix(37.0, 127.0, 0.0, 0f, 1f, 10_000, 10_000),
            ),
            navigation = TripNavigation(
                routeRevision = 1,
                guiding = true,
                destination = TripDestination("confirmed", 37.1, 127.1),
                progress = TripRouteProgress(1, 1_000, 300, 10_000, 10_000),
            ),
            quality = mapOf(
                TripSignal.LOCATION to SignalStatus.AVAILABLE,
                TripSignal.ROUTE_PROGRESS to SignalStatus.AVAILABLE,
            ),
            motion = TripMotion.PARKED,
        )
        val input =
            GildongiAgentInput(
                1,
                requireNotNull(GildongiJourneySession.from(snapshot)),
                GildongiRequestSource.SCREEN,
                PlaceRequest.CONTEXTUAL,
                snapshot,
                TripTime(10_000, 10_000),
            )
        val executor = object : GildongiAgentExecutor {
            override suspend fun execute(
                input: GildongiAgentInput,
                prepared: GildongiPreparedRecommendation,
            ): RecommendationResult = error("Preparation does not call providers")
        }
        val router =
            GildongiJourneyRouter(
                listOf(GildongiTravelAgent(executor), GildongiCommuteAgent(executor)),
            )
        return requireNotNull(requireNotNull(router.select(input)).prepare(input).prepared?.plan)
    }
}
