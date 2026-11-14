package dev.klyves.pleos.gildongi.output.recommendation

import dev.klyves.pleos.gildongi.agent.contract.GildongiJourneySession
import dev.klyves.pleos.gildongi.agent.contract.PlacePoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RecommendationMemoryTest {
    private val session = GildongiJourneySession("journey", 1, 1, 1)
    private val goal = PlacePoint(37.1, 127.1)

    @Test
    fun recentPlacesRetainOnlyThreeDistinctIdsAcrossRouteAndCollectionChanges() {
        val memory = RecommendationMemory()
        for (id in listOf("a", "b", "c", "a", "d")) memory.rememberPlace(session, goal, id)
        assertEquals(
            setOf("c", "a", "d"),
            memory.recentPlaceIds(session.copy(collection = 2, route = 3), goal),
        )
    }

    @Test
    fun aNewContextOrDestinationClearsRecentPlacesAndSpeechIdentity() {
        val memory = RecommendationMemory()
        memory.rememberPlace(session, goal, "a")
        assertTrue(memory.claimAutomaticSpeech("a"))
        assertTrue(memory.recentPlaceIds(session.copy(revision = 2), goal).isEmpty())
        assertTrue(memory.claimAutomaticSpeech("a"))
        memory.rememberPlace(session, goal, "b")
        assertTrue(memory.recentPlaceIds(session, goal.copy(latitude = 38.0)).isEmpty())
    }

    @Test
    fun consecutiveAutomaticRepliesForTheSamePlaceAreNotRepeated() {
        val memory = RecommendationMemory()
        assertTrue(memory.claimAutomaticSpeech("a"))
        assertFalse(memory.claimAutomaticSpeech("a"))
        assertTrue(memory.claimAutomaticSpeech("b"))
        assertTrue(memory.claimAutomaticSpeech("a"))
    }
}
