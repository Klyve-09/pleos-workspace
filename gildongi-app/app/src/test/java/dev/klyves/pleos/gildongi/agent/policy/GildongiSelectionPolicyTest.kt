package dev.klyves.pleos.gildongi.agent.policy

import dev.klyves.pleos.gildongi.agent.commute.GildongiCommutePolicy
import dev.klyves.pleos.gildongi.agent.contract.GildongiModelChoice
import dev.klyves.pleos.gildongi.agent.contract.PlacePoint
import dev.klyves.pleos.gildongi.agent.contract.PlaceRequest
import dev.klyves.pleos.gildongi.agent.contract.RecommendationPlace
import dev.klyves.pleos.gildongi.agent.contract.RoadEstimate
import dev.klyves.pleos.gildongi.agent.contract.TourContentType
import dev.klyves.pleos.gildongi.agent.contract.TourEventPeriod
import dev.klyves.pleos.gildongi.agent.contract.TourPlace
import dev.klyves.pleos.gildongi.agent.contract.VerifiedPlace
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

// 범위: 직접 만든 검증 후보로 선택 요청과 응답 수용 정책을 확인한다. 실제 장소 조회·Jev 통신은 실행하지 않는다.
class GildongiSelectionPolicyTest {
    // 검증: 출근 조회 계획의 두 유형을 모델에 적합 후보로 전달하며 우회 기준과 확신도 검사를 유지한다.
    @Test
    fun contextualCommuteDoesNotTellTheModelEveryAllowedCategoryIsUnmatched() {
        val plan = GildongiCommutePolicy.plan()
        val candidates = plan.categories.map { kind ->
            place(
                kind,
            ).copy(detour = RoadEstimate(100, 20), matchesContext = kind in plan.preferred)
        }
        val request = GildongiSelectionPolicy.request(PlaceRequest.CONTEXTUAL, candidates)
        assertTrue(request.instructions.contains("lower extra driving seconds"))
        assertTrue(request.instructions.contains("lower numeric suffix in id"))
        assertEquals(listOf("PARKING", "CONVENIENCE"), request.options.map { it.category })
        assertTrue(request.options.all { it.matchesContext == true })
        assertTrue(request.options.all { it.eventDayPriority == 0 })
        assertNull(GildongiSelectionPolicy.accepted(GildongiModelChoice("p0", 0.69), request))
        assertEquals(
            "p1",
            GildongiSelectionPolicy.accepted(GildongiModelChoice("p1", 0.70), request),
        )
    }

    // 검증: 확신도 0.69·미등록 ID·NaN은 거절하고 0.70의 등록 후보와 확신도 1.0의 판단 보류를 수용한다.
    @Test
    fun theAgentOwnsConfidenceAndCandidateIdentityChecks() {
        val request = GildongiSelectionPolicy.request(
            PlaceRequest.CAFE,
            listOf(place(PlaceRequest.CAFE)),
        )
        assertNull(GildongiSelectionPolicy.accepted(GildongiModelChoice("p0", 0.69), request))
        assertNull(GildongiSelectionPolicy.accepted(GildongiModelChoice("p9", 0.99), request))
        assertNull(GildongiSelectionPolicy.accepted(GildongiModelChoice("p0", Double.NaN), request))
        assertNull(GildongiSelectionPolicy.accepted(GildongiModelChoice("p0", 1.01), request))
        assertEquals(
            "p0",
            GildongiSelectionPolicy.accepted(GildongiModelChoice("p0", 0.70), request),
        )
        assertEquals(
            "defer",
            GildongiSelectionPolicy.accepted(GildongiModelChoice("defer", 1.0), request),
        )
        assertEquals(
            "none",
            GildongiSelectionPolicy.accepted(GildongiModelChoice("none", 1.0), request),
        )
    }

    // 검증: 출근 후보 요청에 우회 시간·거리와 임시 ID를 전달하고 전체 요청 문자열에서 원본 ID·이름·주소·좌표를 제외한다.
    // 범위: 모델 어댑터에 전달하는 계약 객체를 검사하며 실제 HTTP 본문 직렬화는 별도 어댑터 테스트의 책임이다.
    @Test
    fun commuteSelectionUsesVerifiedDetoursAndOnlyTemporaryIds() {
        val request = GildongiSelectionPolicy.request(
            PlaceRequest.PARKING,
            listOf(place(PlaceRequest.PARKING).copy(detour = RoadEstimate(100, 20))),
        )
        assertTrue(request.instructions.contains("lower extra driving seconds"))
        assertEquals("p0", request.options.single().id)
        assertEquals(100, request.options.single().meters)
        assertEquals(20, request.options.single().seconds)
        assertTrue(request.options.single().description.startsWith("Verified candidate p0:"))
        val exposed = request.toString()
        for (privateValue in listOf(
            "provider:private-id",
            "private-name",
            "private-address",
            "37.123456",
            "127.654321",
            "37.123457",
            "127.654322",
        )) {
            assertFalse("선택 요청에 원본 정보가 포함됨: $privateValue", exposed.contains(privateValue))
        }
    }

    // 검증: 관측된 혼합 후보 수치에서 가까운 카페를 먼저 두고, Jev에도 같은 비교 순서를 전달한다.
    @Test
    fun mixedTravelUsesTheSameOrderedFactsForCandidateIdsAndModelInstructions() {
        val attraction = place(PlaceRequest.ATTRACTION)
            .copy(road = RoadEstimate(1_484, 274), matchesContext = true)
        val event = event(0, RoadEstimate(1_484, 274)).copy(matchesContext = true)
        val cafe = place(PlaceRequest.CAFE)
            .copy(road = RoadEstimate(48, 11), matchesContext = true)
        val ordered = GildongiSelectionPolicy.orderedCandidates(listOf(attraction, event, cafe))
        assertEquals(listOf(cafe, attraction, event), ordered)
        val request = GildongiSelectionPolicy.request(PlaceRequest.CONTEXTUAL, ordered)
        assertEquals("CAFE", request.options.first().category)
        assertEquals(11, request.options.first().seconds)
        assertEquals(0, request.options.last().daysUntilEvent)
        assertTrue(request.options.all { it.eventDayPriority == 0 })
        val positions = listOf(
            "matchesContext=true",
            "lower eventDayPriority",
            "lower seconds",
            "lower meters",
            "lower numeric suffix in id",
        ).map { request.instructions.indexOf(it) }
        assertTrue(positions.all { it >= 0 })
        assertEquals(positions.sorted(), positions)
    }

    // 검증: 명시한 관심 유형은 이동 시간이 짧은 비선호 후보보다 먼저 비교한다.
    @Test
    fun anExplicitJourneyPreferenceStillOutranksAShorterFallback() {
        val preferred = place(PlaceRequest.LODGING)
            .copy(road = RoadEstimate(3_500, 590), matchesContext = true)
        val fallback = place(PlaceRequest.CAFE).copy(road = RoadEstimate(48, 11))
        assertEquals(
            listOf(preferred, fallback),
            GildongiSelectionPolicy.orderedCandidates(listOf(fallback, preferred)),
        )
    }

    // 검증: 행사 일정은 오늘/비행사 0과 예정일 순으로 비교하고, 같은 일정 단계에서는 이동 시간을 비교한다.
    @Test
    fun eventTimingAndMissingDatesFollowTheDocumentedComparisonOrder() {
        val upcoming = event(3, RoadEstimate(100, 10))
        val current = event(0, RoadEstimate(500, 200))
        val cafe = place(PlaceRequest.CAFE).copy(road = RoadEstimate(400, 60))
        assertEquals(
            listOf(cafe, current, upcoming),
            GildongiSelectionPolicy.orderedCandidates(listOf(upcoming, current, cafe)),
        )
        val request = GildongiSelectionPolicy.request(PlaceRequest.EVENT, listOf(current, upcoming))
        assertEquals(listOf(0, 3), request.options.map { it.daysUntilEvent })
        assertEquals(listOf(0, 3), request.options.map { it.eventDayPriority })
        val eventPriorityIndex = request.instructions.indexOf("eventDayPriority")
        val drivingTimeIndex = request.instructions.indexOf("seconds")
        assertTrue(eventPriorityIndex < drivingTimeIndex)
    }

    // 검증: 유형별 요청 모두 동률 기준과 추천 없음/보류 조건을 명시하며, 미조회 실시간 정보를 요구하지 않는다.
    @Test
    fun equalCandidatesHaveAStableTieBreakWithoutInventingNewRequirements() {
        val first = place(PlaceRequest.CAFE)
        val second = place(PlaceRequest.RESTAURANT)
        assertEquals(
            listOf(first, second),
            GildongiSelectionPolicy.orderedCandidates(listOf(first, second)),
        )
        for (kind in listOf(
            PlaceRequest.CAFE,
            PlaceRequest.EVENT,
            PlaceRequest.LODGING,
            PlaceRequest.CONTEXTUAL,
            PlaceRequest.PARKING,
        )) {
            val request = GildongiSelectionPolicy.request(kind, listOf(first, second))
            assertTrue(request.instructions.contains("lower numeric suffix in id"))
            assertTrue(
                request.instructions.contains("not unstated personal taste or live availability"),
            )
            assertTrue(request.instructions.contains("Choose none if the candidates list is empty"))
            assertTrue(
                request.instructions.contains("required comparison field is missing or invalid"),
            )
        }
    }

    private fun event(days: Int, road: RoadEstimate): VerifiedPlace {
        val date = LocalDate.of(2026, 11, 14).plusDays(days.toLong())
        val place = place(PlaceRequest.EVENT)
        return place.copy(
            place = place.place.copy(
                tour = TourPlace(
                    "fixture-event",
                    TourContentType.EVENT,
                    null,
                    TourEventPeriod(date, date.plusDays(1), days),
                    null,
                ),
            ),
            road = road,
        )
    }

    private fun place(kind: PlaceRequest) = VerifiedPlace(
        RecommendationPlace(
            "provider:private-id",
            "private-name",
            "private-address",
            PlacePoint(37.123456, 127.654321),
            PlacePoint(37.123457, 127.654322),
            "provider:private-id",
        ),
        RoadEstimate(500, 100),
        null,
        kind,
    )
}
