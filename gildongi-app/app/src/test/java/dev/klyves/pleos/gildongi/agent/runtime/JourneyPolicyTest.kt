package dev.klyves.pleos.gildongi.agent.runtime

import dev.klyves.pleos.gildongi.agent.commute.GildongiCommutePolicy
import dev.klyves.pleos.gildongi.agent.contract.RoadEstimate
import dev.klyves.pleos.gildongi.agent.travel.GildongiTravelPolicy
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class JourneyPolicyTest {
    @Test
    fun travelAccessAllowsTheExistingLimitAndRejectsEitherExcess() {
        assertTrue(GildongiTravelPolicy.accepts(RoadEstimate(4_000, 600)))
        assertFalse(GildongiTravelPolicy.accepts(RoadEstimate(4_001, 600)))
        assertFalse(GildongiTravelPolicy.accepts(RoadEstimate(4_000, 601)))
    }

    @Test
    fun commuteDetoursKeepTheirOwnSmallerBudget() {
        assertTrue(GildongiCommutePolicy.accepts(RoadEstimate(500, 120)))
        assertFalse(GildongiCommutePolicy.accepts(RoadEstimate(501, 120)))
        assertFalse(GildongiCommutePolicy.accepts(RoadEstimate(500, 121)))
        assertFalse(GildongiCommutePolicy.accepts(RoadEstimate(4_000, 600)))
    }
}
