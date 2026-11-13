package dev.klyves.pleos.gildongi.agent.runtime

import dev.klyves.pleos.gildongi.agent.commute.GildongiCommutePolicy
import dev.klyves.pleos.gildongi.agent.contract.RoadEstimate
import dev.klyves.pleos.gildongi.agent.travel.GildongiTravelPolicy
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 범위: 직접 만든 거리·시간 수치로 두 정책의 상한만 확인한다. 실제 Kakao 경로값과 후보 도달 가능성 검증은 포함하지 않는다.
class JourneyPolicyTest {
    // 검증: 여행 접근 거리 4,000m·시간 600초는 허용하고 어느 한쪽이라도 1을 초과하면 거절한다.
    @Test
    fun travelAccessAllowsTheExistingLimitAndRejectsEitherExcess() {
        assertTrue(GildongiTravelPolicy.accepts(RoadEstimate(4_000, 600)))
        assertFalse(GildongiTravelPolicy.accepts(RoadEstimate(4_001, 600)))
        assertFalse(GildongiTravelPolicy.accepts(RoadEstimate(4_000, 601)))
    }

    // 검증: 출근 우회 거리 500m·시간 120초는 허용하고 초과값 및 여행 수준의 우회는 거절한다.
    @Test
    fun commuteDetoursKeepTheirOwnSmallerBudget() {
        assertTrue(GildongiCommutePolicy.accepts(RoadEstimate(500, 120)))
        assertFalse(GildongiCommutePolicy.accepts(RoadEstimate(501, 120)))
        assertFalse(GildongiCommutePolicy.accepts(RoadEstimate(500, 121)))
        assertFalse(GildongiCommutePolicy.accepts(RoadEstimate(4_000, 600)))
    }
}
