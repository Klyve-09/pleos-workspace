package dev.klyves.pleos.gildongi.agent.policy

import dev.klyves.pleos.gildongi.agent.commute.GildongiCommutePolicy
import dev.klyves.pleos.gildongi.agent.contract.GildongiModelChoice
import dev.klyves.pleos.gildongi.agent.contract.PlacePoint
import dev.klyves.pleos.gildongi.agent.contract.PlaceRequest
import dev.klyves.pleos.gildongi.agent.contract.RecommendationPlace
import dev.klyves.pleos.gildongi.agent.contract.RoadEstimate
import dev.klyves.pleos.gildongi.agent.contract.VerifiedPlace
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
        assertTrue(request.instructions.contains("least extra driving time"))
        assertTrue(request.instructions.contains("lowest numeric candidate ID"))
        assertEquals(listOf("PARKING", "CONVENIENCE"), request.options.map { it.category })
        assertTrue(request.options.all { it.matchesContext == true })
        assertTrue(request.options.all { it.description.contains("Journey priority: true") })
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
        assertEquals(
            "p0",
            GildongiSelectionPolicy.accepted(GildongiModelChoice("p0", 0.70), request),
        )
        assertEquals(
            "defer",
            GildongiSelectionPolicy.accepted(GildongiModelChoice("defer", 1.0), request),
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
        assertTrue(request.instructions.contains("least extra driving time"))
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
