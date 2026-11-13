package dev.klyves.pleos.gildongi.context.journey

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

// 범위: 여정 상태 객체에 고정 시각과 최근 이동 기록을 직접 전달한다. Gleo Intent·파일 IO·SavedStateHandle·TTS 수명은 포함하지 않는다.
class JourneyEntryStateTest {
    private val now = 1_800_000_000_000L
    private val previous = RecentJourney("previous", "안양으로 출근 중", now - 1000)

    // 검증: 유효한 최근 이동을 읽으면 이전 이동 확인 후보만 보관하고 활성 맥락이나 처리 완료 상태를 만들지 않는다.
    @Test
    fun loadingOnlyOffersAConfirmationAndNeverActivatesTheRecord() {
        val entry = JourneyEntryState().loaded(previous, now)
        assertEquals(JourneyEntryPhase.CONFIRMING_PREVIOUS, entry.phase)
        assertNull(entry.active)
        assertEquals(previous, entry.record)
        assertFalse(entry.promptHandled)
    }

    // 검증: 종료·정확히 24시간 경과·미래·누락 기록은 제외하고 24시간보다 1ms 짧은 기록은 계속하기 후보로 허용한다.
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

    // 검증: 새 문장을 먼저 접수한 상태에서는 뒤늦은 최근 이동 조회 성공·실패를 무시하고 정규화한 문장과 새 ID를 유지한다.
    @Test
    fun aNewRequestWinsAgainstLateReadSuccessAndFailure() {
        val entry = JourneyEntryState().openSituation(" 군산으로   여행 중 ", now, "new")
        assertSame(entry, entry.loaded(previous, now))
        assertSame(entry, entry.loaded(null, now, failed = true))
        assertEquals("군산으로 여행 중", entry.active?.situationText)
        assertEquals("new", entry.record?.id)
    }

    // 검증: 계속하기는 이전 ID를 유지하고 활성 상태의 반복 계속하기·오래된 종료 요청은 무시하며 새 접수는 ID와 갱신 번호를 바꾼다.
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

    // 검증: 확인 중 만료된 기록과 명시적으로 종료한 기록은 다시 활성화하지 않고 종료 기록을 새 실행에서도 제외한다.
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

    // 검증: 공백·201자 입력은 실패하며 기존 확인 후보를 유지하고, 이모지 200개는 Unicode 문자 수 제한을 만족한다.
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
