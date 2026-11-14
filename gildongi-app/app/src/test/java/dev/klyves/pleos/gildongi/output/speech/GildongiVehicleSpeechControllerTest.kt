package dev.klyves.pleos.gildongi.output.speech

import dev.klyves.pleos.gildongi.agent.contract.GildongiJourneySession
import dev.klyves.pleos.gildongi.agent.contract.GildongiVehicleAdvice
import dev.klyves.pleos.gildongi.agent.contract.GildongiVehicleAgentInput
import dev.klyves.pleos.gildongi.agent.contract.GildongiVehicleAgentResult
import dev.klyves.pleos.gildongi.agent.contract.VehicleAdviceEvidence
import dev.klyves.pleos.gildongi.agent.contract.VehicleAdviceKind
import dev.klyves.pleos.gildongi.context.journey.JourneyContext
import dev.klyves.pleos.gildongi.context.journey.JourneyEntryPhase
import dev.klyves.pleos.gildongi.context.model.TripJourney
import dev.klyves.pleos.gildongi.context.model.TripSnapshot
import dev.klyves.pleos.gildongi.context.model.TripTime
import dev.klyves.pleos.gildongi.output.recommendation.VehicleAdviceOutput
import dev.klyves.pleos.gildongi.output.recommendation.VehicleAdvicePhase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 출력 정책 시험: 실제 TTS·오디오 포커스·SDK는 호출 기록과 허용 조건으로 대체한다.
class GildongiVehicleSpeechControllerTest {
    @Test
    fun stableAdviceSpeaksOnceWithoutAReadActionAndPeriodicRefreshDoesNotRepeatIt() {
        val f = Fixture()
        f.update()
        f.advance(1_499)
        assertTrue(f.spoken.isEmpty())
        f.advance(1)
        assertEquals(listOf(VehicleAdviceKind.GROUP_BREAK), f.spoken.map { it.proposal?.kind })
        repeat(4) { f.advance(30_001) }
        assertEquals(1, f.spoken.size)
    }

    @Test
    fun busySpeechOrNavigationDefersAdviceUntilAllowedWithoutLosingIt() {
        val f = Fixture()
        f.allowed = false
        f.update()
        f.advance(10_000)
        assertTrue(f.spoken.isEmpty())
        f.allowed = true
        f.update()
        assertEquals(1, f.spoken.size)
    }

    @Test
    fun losingCurrentEvidenceDiscardsPendingAdviceAndRevokesSpeech() {
        val f = Fixture()
        f.update()
        f.current = false
        f.advance(2_000)
        assertTrue(f.spoken.isEmpty())
        f.current = true
        f.update()
        f.advance(1_500)
        assertEquals(1, f.spoken.size)
        f.current = false
        assertFalse(requireNotNull(f.continueSpeech).invoke())
    }

    @Test
    fun navigationInterruptsSpeechAndDoesNotReplayTheSameCueAfterItFinishes() {
        val f = Fixture()
        f.update()
        f.advance(1_500)
        f.current = false // A navigation prompt starts; the playback guard must stop speech.
        assertFalse(requireNotNull(f.continueSpeech).invoke())
        f.update()
        f.current = true
        f.advance(2_000)
        assertEquals(1, f.spoken.size)

        val original = f.output
        val proposal = GildongiVehicleAdvice(VehicleAdviceKind.ARRIVAL_PARKING, emptySet())
        f.output = original.copy(result = original.result?.copy(proposals = listOf(proposal)))
        f.update()
        f.advance(1_500)
        assertEquals(2, f.spoken.size)
        f.output = original
        f.update()
        f.advance(30_001)
        assertEquals(2, f.spoken.size)
    }

    @Test
    fun aNewPriorityReplacesThePendingMessageBeforeItIsSpoken() {
        val f = Fixture()
        f.update()
        f.advance(1_000)
        val proposal = GildongiVehicleAdvice(VehicleAdviceKind.CLOSE_DOORS, emptySet())
        val result = requireNotNull(f.output.result).copy(proposals = listOf(proposal))
        f.output = f.output.copy(result = result)
        f.update()
        f.advance(1_499)
        assertTrue(f.spoken.isEmpty())
        f.advance(1)
        assertEquals(listOf(VehicleAdviceKind.CLOSE_DOORS), f.spoken.map { it.proposal?.kind })
    }

    @Test
    fun collectionRouteChangesAndRecreationDoNotRepeatButANewJourneyCanSpeak() {
        val memory = GildongiVehicleSpeechMemory()
        val f = Fixture(memory)
        f.update()
        f.advance(1_500)
        val recreated = Fixture(memory)
        val result = requireNotNull(recreated.output.result)
        recreated.output = recreated.output.copy(
            result = result.copy(
                input = result.input.copy(
                    session = result.input.session.copy(collection = 2, route = 2),
                ),
            ),
        )
        recreated.update()
        recreated.advance(2_000)
        assertTrue(recreated.spoken.isEmpty())
        val previous = requireNotNull(recreated.output.result)
        recreated.output = recreated.output.copy(
            result = previous.copy(
                input = previous.input.copy(session = previous.input.session.copy(revision = 2)),
            ),
        )
        recreated.update()
        recreated.advance(1_500)
        assertEquals(1, recreated.spoken.size)
    }

    @Test
    fun noProposalAndUnavailableAreExplainedOnceAndRealAdviceCanFollow() {
        val f = Fixture()
        val ready = f.output
        for (phase in listOf(VehicleAdvicePhase.UNAVAILABLE, VehicleAdvicePhase.NO_PROPOSAL)) {
            f.output = ready.copy(
                phase = phase,
                result = ready.result?.copy(proposals = emptyList()),
            )
            f.update()
            f.advance(1_500)
            f.advance(30_001)
        }
        f.output = ready
        f.update()
        f.advance(1_500)
        assertEquals(
            listOf(
                VehicleAdvicePhase.UNAVAILABLE,
                VehicleAdvicePhase.NO_PROPOSAL,
                VehicleAdvicePhase.READY,
            ),
            f.spoken.map { it.phase },
        )
    }

    @Test
    fun waitingForContextNeverSpeaksVehicleAdviceAndInterruptedAttemptsDoNotLoop() {
        val f = Fixture()
        val ready = f.output
        for (phase in listOf(
            VehicleAdvicePhase.IDLE,
            VehicleAdvicePhase.CONFIRMING_PREVIOUS,
            VehicleAdvicePhase.NEEDS_CONTEXT,
        )) {
            f.output = VehicleAdviceOutput(phase)
            f.update()
            f.advance(2_000)
        }
        assertTrue(f.spoken.isEmpty())
        f.output = ready
        f.update()
        f.advance(1_500)
        f.controller.resetPending()
        f.advance(2_000)
        assertEquals(1, f.spoken.size)
    }

    private class Fixture(memory: GildongiVehicleSpeechMemory = GildongiVehicleSpeechMemory()) {
        var time = 100_000L
        var allowed = true
        var current = true
        val spoken = mutableListOf<VehicleAdviceOutput>()
        var continueSpeech: (() -> Boolean)? = null
        var output = VehicleAdviceOutput(
            VehicleAdvicePhase.READY,
            GildongiVehicleAgentResult(
                GildongiVehicleAgentInput(
                    GildongiJourneySession("journey", 1, 1, null),
                    TripSnapshot(
                        TripJourney(
                            JourneyEntryPhase.ACTIVE,
                            "journey",
                            JourneyContext("함께 여행 중", 1),
                            1,
                            null,
                        ),
                    ),
                    TripTime(time, 1_700_000_000_000),
                ),
                listOf(GildongiVehicleAdvice(VehicleAdviceKind.GROUP_BREAK, emptySet())),
                setOf(VehicleAdviceEvidence.BATTERY),
            ),
        )
        val controller = GildongiVehicleSpeechController(memory, { time }) { value, current ->
            spoken += value
            continueSpeech = current
        }

        fun update() = controller.update(output, allowed) { current }
        fun advance(millis: Long) {
            time += millis
            update()
        }
    }
}
