package dev.klyves.pleos.gildongi.context.journey

enum class JourneyEntryPhase { PREPARING, AWAITING_NEW, CONFIRMING_PREVIOUS, ACTIVE }
enum class JourneyActivation { NEW, CONTINUED }
enum class JourneyPersistence { IDLE, SAVING, SAVED, FAILED, UNCONFIRMED, READ_FAILED }

/** One app-owned record. It never contains a destination, SDK snapshot or navigation route. */
data class RecentJourney(
    val id: String,
    val situationText: String,
    val updatedAtMillis: Long,
    val ended: Boolean = false,
) {
    fun isEligible(now: Long): Boolean = !ended &&
        updatedAtMillis > 0 &&
        now >= updatedAtMillis &&
        now - updatedAtMillis < MAX_AGE_MILLIS

    companion object {
        const val FORMAT_VERSION = 1
        const val MAX_AGE_MILLIS = 24 * 60 * 60 * 1000L
    }
}

/** SDK connection state is deliberately outside the entry state machine. */
data class JourneyEntryState(
    val phase: JourneyEntryPhase = JourneyEntryPhase.PREPARING,
    val active: JourneyContext? = null,
    val record: RecentJourney? = null,
    val revision: Long = 0,
    val promptHandled: Boolean = false,
    val persistence: JourneyPersistence = JourneyPersistence.IDLE,
    val activation: JourneyActivation? = null,
) {
    fun loaded(recent: RecentJourney?, now: Long, failed: Boolean = false): JourneyEntryState {
        // A new external request always wins over a late disk read.
        if (phase != JourneyEntryPhase.PREPARING) return this
        val candidate = recent?.takeIf { it.isEligible(now) }
        return copy(
            phase = if (candidate ==
                null
            ) {
                JourneyEntryPhase.AWAITING_NEW
            } else {
                JourneyEntryPhase.CONFIRMING_PREVIOUS
            },
            record = candidate,
            persistence = if (failed) JourneyPersistence.READ_FAILED else JourneyPersistence.IDLE,
        )
    }

    fun openSituation(text: String, now: Long, id: String): JourneyEntryState {
        val normalized = JourneyContext.normalize(text)
        val nextRevision = Math.addExact(revision, 1L)
        return copy(
            phase = JourneyEntryPhase.ACTIVE,
            active = JourneyContext(normalized, nextRevision),
            record = RecentJourney(id, normalized, now),
            revision = nextRevision,
            promptHandled = true,
            persistence = JourneyPersistence.SAVING,
            activation = JourneyActivation.NEW,
        )
    }

    fun continueJourney(now: Long): JourneyEntryState {
        if (phase == JourneyEntryPhase.ACTIVE) return this
        val previous = record?.takeIf { it.isEligible(now) }
            ?: return copy(
                phase = JourneyEntryPhase.AWAITING_NEW,
                record = null,
                promptHandled = true,
            )
        val nextRevision = Math.addExact(revision, 1L)
        return copy(
            phase = JourneyEntryPhase.ACTIVE,
            active = JourneyContext(previous.situationText, nextRevision),
            record = previous.copy(updatedAtMillis = now),
            revision = nextRevision,
            promptHandled = true,
            persistence = JourneyPersistence.SAVING,
            activation = JourneyActivation.CONTINUED,
        )
    }

    fun endJourney(now: Long, expectedRevision: Long = revision): JourneyEntryState {
        if (phase != JourneyEntryPhase.ACTIVE || expectedRevision != revision) return this
        return copy(
            phase = JourneyEntryPhase.AWAITING_NEW,
            active = null,
            record = requireNotNull(record).copy(updatedAtMillis = now, ended = true),
            revision = Math.addExact(revision, 1L),
            promptHandled = true,
            persistence = JourneyPersistence.SAVING,
            activation = null,
        )
    }
}
