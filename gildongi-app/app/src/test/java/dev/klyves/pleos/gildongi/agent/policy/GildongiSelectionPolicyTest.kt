package dev.klyves.pleos.gildongi.agent.policy

import dev.klyves.pleos.gildongi.agent.contract.GildongiModelChoice
import dev.klyves.pleos.gildongi.agent.contract.PlacePoint
import dev.klyves.pleos.gildongi.agent.contract.PlaceRequest
import dev.klyves.pleos.gildongi.agent.contract.RecommendationPlace
import dev.klyves.pleos.gildongi.agent.contract.RoadEstimate
import dev.klyves.pleos.gildongi.agent.contract.VerifiedPlace
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GildongiSelectionPolicyTest {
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

    @Test
    fun commuteSelectionUsesVerifiedDetoursAndOnlyTemporaryIds() {
        val request = GildongiSelectionPolicy.request(
            PlaceRequest.PARKING,
            listOf(place(PlaceRequest.PARKING).copy(detour = RoadEstimate(100, 20))),
        )
        assertTrue(request.instructions.contains("least extra driving time"))
        assertEquals("p0", request.options.single().id)
        assertEquals(20, request.options.single().seconds)
        assertTrue(request.options.single().description.startsWith("Verified candidate p0:"))
    }

    private fun place(kind: PlaceRequest) = VerifiedPlace(
        RecommendationPlace(
            "provider:private-id",
            "private-name",
            "private-address",
            PlacePoint(37.0, 127.0),
            PlacePoint(37.0, 127.0),
            "provider:private-id",
        ),
        RoadEstimate(500, 100),
        null,
        kind,
    )
}
