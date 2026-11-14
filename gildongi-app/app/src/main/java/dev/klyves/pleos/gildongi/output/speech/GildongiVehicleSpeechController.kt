package dev.klyves.pleos.gildongi.output.speech

import androidx.lifecycle.ViewModel
import dev.klyves.pleos.gildongi.agent.contract.GildongiJourneySession
import dev.klyves.pleos.gildongi.output.recommendation.VehicleAdviceOutput
import dev.klyves.pleos.gildongi.output.recommendation.VehicleAdvicePhase

/** Remembers attempted announcements across Activity recreation, collection and route changes. */
internal class GildongiVehicleSpeechMemory : ViewModel() {
    private var journey: Pair<String, Long>? = null
    private val announced = mutableSetOf<String>()

    fun contains(session: GildongiJourneySession, cue: String): Boolean =
        journey == (session.journey to session.revision) && cue in announced

    fun claim(session: GildongiJourneySession, cue: String) {
        val key = session.journey to session.revision
        if (journey != key) {
            journey = key
            announced.clear()
        }
        announced += cue
    }
}

/** Speaks stable, current parked advice once per journey and cue without queuing stale results. */
internal class GildongiVehicleSpeechController(
    private val memory: GildongiVehicleSpeechMemory,
    private val now: () -> Long,
    private val speak: (VehicleAdviceOutput, () -> Boolean) -> Unit,
) {
    private data class Pending(
        val session: GildongiJourneySession,
        val cue: String,
        val since: Long,
    )

    private var pending: Pending? = null

    fun update(output: VehicleAdviceOutput, canSpeak: Boolean, stillCurrent: () -> Boolean) {
        val session = output.result?.input?.session
        val cue = when (output.phase) {
            VehicleAdvicePhase.READY -> output.proposal?.kind?.name
            VehicleAdvicePhase.NO_PROPOSAL, VehicleAdvicePhase.UNAVAILABLE -> output.phase.name
            else -> null
        }
        if (session == null || cue == null || memory.contains(session, cue) || !stillCurrent()) {
            resetPending()
            return
        }
        val time = now()
        val waiting = pending
        if (waiting == null ||
            waiting.session != session ||
            waiting.cue != cue ||
            time < waiting.since
        ) {
            pending = Pending(session, cue, time)
            return
        }
        // Vehicle reads arrive separately. Let the highest-priority visible advice settle first.
        if (!canSpeak || time - waiting.since < 1_500L) return
        // Claim before output: focus denial, interruption and recreation must not cause a loop.
        memory.claim(session, cue)
        resetPending()
        speak(output, stillCurrent)
    }

    fun resetPending() {
        pending = null
    }
}
