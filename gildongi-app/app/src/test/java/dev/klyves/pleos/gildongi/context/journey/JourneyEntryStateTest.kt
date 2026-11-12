package dev.klyves.pleos.gildongi.context.journey

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class JourneyEntryStateTest {
    private val now = 1_800_000_000_000L
    private val previous = RecentJourney("previous", "안양으로 출근 중", now - 1000)

    @Test
    fun loadingOnlyOffersAConfirmationAndNeverActivatesTheRecord() {
        val entry = JourneyEntryState().loaded(previous, now)
        assertEquals(JourneyEntryPhase.CONFIRMING_PREVIOUS, entry.phase)
        assertNull(entry.active)
        assertEquals(previous, entry.record)
        assertFalse(entry.promptHandled)
    }

    @Test
    fun endedExpiredFutureAndMissingRecordsWaitForANewJourney() {
        for (record in listOf(
            null,
            previous.copy(ended = true),
            previous.copy(
                updatedAtMillis =
                now - RecentJourney.MAX_AGE_MILLIS,
            ),
            previous.copy(updatedAtMillis = now + 1),
        )) {
            val entry = JourneyEntryState().loaded(record, now)
            assertEquals(JourneyEntryPhase.AWAITING_NEW, entry.phase)
            assertNull(entry.active)
            assertNull(entry.record)
        }
        assertTrue(
            previous.copy(updatedAtMillis = now - RecentJourney.MAX_AGE_MILLIS + 1).isEligible(now),
        )
    }

    @Test
    fun aNewRequestWinsAgainstLateReadSuccessAndFailure() {
        val entry = JourneyEntryState().openSituation(" 군산으로   여행 중 ", now, "new")
        assertSame(entry, entry.loaded(previous, now))
        assertSame(entry, entry.loaded(null, now, failed = true))
        assertEquals("군산으로 여행 중", entry.active?.situationText)
        assertEquals("new", entry.record?.id)
    }

    @Test
    fun continueKeepsJourneyIdentityAndActiveContinueKeepsRevision() {
        val entry = JourneyEntryState().loaded(previous, now).continueJourney(now)
        assertEquals(previous.id, entry.record?.id)
        assertEquals(1L, entry.active?.revision)
        assertEquals(now, entry.record?.updatedAtMillis)
        assertSame(entry, entry.continueJourney(now + 100))
        assertSame(entry, entry.endJourney(now + 100, expectedRevision = 0))
        val replacement = entry.openSituation(previous.situationText, now + 100, "new")
        assertNotEquals(entry.record?.id, replacement.record?.id)
        assertEquals(2L, replacement.active?.revision)
    }

    @Test
    fun expirationWhileConfirmingAndAnExplicitEndCannotBeContinued() {
        val expired = JourneyEntryState().loaded(previous, now).continueJourney(
            now + RecentJourney.MAX_AGE_MILLIS,
        )
        assertNull(expired.active)
        val ended = JourneyEntryState().openSituation(
            previous.situationText,
            now,
            "new",
        ).endJourney(
            now + 1,
        )
        assertTrue(requireNotNull(ended.record).ended)
        assertNull(ended.active)
        assertNull(ended.continueJourney(now + 2).active)
        assertEquals(
            JourneyEntryPhase.AWAITING_NEW,
            JourneyEntryState().loaded(
                ended.record,
                now + 2,
            ).phase,
        )
    }

    @Test
    fun invalidNewInputDoesNotMutateTheExistingEntry() {
        val entry = JourneyEntryState().loaded(previous, now)
        for (text in listOf("  ", "가".repeat(201))) {
            assertTrue(runCatching { entry.openSituation(text, now, "new") }.isFailure)
            assertEquals(previous, entry.record)
            assertNull(entry.active)
        }
        assertEquals(200, JourneyContext.normalize("😀".repeat(200)).codePointCount(0, 400))
    }
}
