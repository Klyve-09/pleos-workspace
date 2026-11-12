package dev.klyves.pleos.gildongi.app.entry

import android.os.Bundle
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.klyves.pleos.gildongi.context.journey.JourneyActivation
import dev.klyves.pleos.gildongi.context.journey.JourneyContext
import dev.klyves.pleos.gildongi.context.journey.JourneyEntryPhase
import dev.klyves.pleos.gildongi.context.journey.JourneyEntryState
import dev.klyves.pleos.gildongi.context.journey.JourneyPersistence
import dev.klyves.pleos.gildongi.context.journey.RecentJourney
import dev.klyves.pleos.gildongi.context.journey.RecentJourneyStore
import dev.klyves.pleos.gildongi.input.command.ContinueFailure
import dev.klyves.pleos.gildongi.input.command.GildongiJourneyInput
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

/** Owns task restoration, asynchronous persistence and entry policy; SDK owners stay independent. */
class JourneyContextViewModel(
    private val savedState: SavedStateHandle,
    private val store: RecentJourneyStore,
    private val now: () -> Long = System::currentTimeMillis,
) : ViewModel(),
    GildongiJourneyInput {
    private val mutableState = MutableStateFlow(
        restore(savedState[STATE_KEY]) ?: JourneyEntryState(),
    )
    override val state = mutableState.asStateFlow()
    private val writes = Channel<Pair<Long, RecentJourney>>(Channel.UNLIMITED)
    private var mutation = 0L
    private var requestVersion = 0L
    private val loading = viewModelScope.launch {
        if (state.value.phase != JourneyEntryPhase.PREPARING) return@launch
        val result = try {
            val record = withTimeout(2_000) { store.read() }
            state.value.loaded(record, now())
        } catch (error: Exception) {
            if (error is CancellationException &&
                !kotlin.coroutines.coroutineContext.isActive
            ) {
                throw error
            }
            state.value.loaded(null, now(), failed = true)
        }
        update(result)
    }

    init {
        viewModelScope.launch {
            for ((ticket, record) in writes) {
                val persistence = try {
                    withTimeout(2_000) { store.write(record) }
                    JourneyPersistence.SAVED
                } catch (error: Exception) {
                    if (error is CancellationException &&
                        !kotlin.coroutines.coroutineContext.isActive
                    ) {
                        throw error
                    }
                    JourneyPersistence.FAILED
                }
                if (ticket == mutation) update(state.value.copy(persistence = persistence))
            }
        }
    }

    override fun receivedGleoRequest() {
        requestVersion++
        dismissStartupPrompt()
    }

    override fun dismissStartupPrompt() {
        if (!state.value.promptHandled) update(state.value.copy(promptHandled = true))
    }

    override fun applySituation(text: String): JourneyContext {
        val next = state.value.openSituation(text, now(), UUID.randomUUID().toString())
        persist(next)
        return requireNotNull(next.active)
    }

    override fun continueJourney(onResult: (JourneyContext?, ContinueFailure) -> Unit) {
        val request = requestVersion
        viewModelScope.launch {
            loading.join()
            if (request != requestVersion) {
                onResult(null, ContinueFailure.SUPERSEDED)
                return@launch
            }
            val previous = state.value
            val next = previous.continueJourney(now())
            if (next != previous && next.active != null) persist(next) else update(next)
            onResult(
                next.active,
                if (next.persistence ==
                    JourneyPersistence.READ_FAILED
                ) {
                    ContinueFailure.READ_FAILED
                } else {
                    ContinueFailure.NONE
                },
            )
        }
    }

    fun endJourney(expectedRevision: Long): Boolean {
        val next = state.value.endJourney(now(), expectedRevision)
        if (next == state.value) return false
        persist(next)
        return true
    }

    /** Claim before output so interruption, rotation and task restoration cannot replay speech. */
    fun claimStartupPrompt(): JourneyEntryState? {
        val current = state.value
        if (current.promptHandled ||
            current.phase !in setOf(
                JourneyEntryPhase.AWAITING_NEW,
                JourneyEntryPhase.CONFIRMING_PREVIOUS,
            )
        ) {
            return null
        }
        update(current.copy(promptHandled = true))
        return current
    }

    private fun persist(next: JourneyEntryState) {
        update(next)
        writes.trySend(++mutation to requireNotNull(next.record))
    }

    private fun update(next: JourneyEntryState) {
        savedState[STATE_KEY] = Bundle().apply {
            putString("phase", next.phase.name)
            putLong("revision", next.revision)
            putBoolean("promptHandled", next.promptHandled)
            putString("persistence", next.persistence.name)
            next.activation?.let { putString("activation", it.name) }
            next.record?.let {
                putString("id", it.id)
                putString("text", it.situationText)
                putLong("time", it.updatedAtMillis)
                putBoolean("ended", it.ended)
            }
        }
        mutableState.value = next
    }

    private fun restore(bundle: Bundle?): JourneyEntryState? = runCatching {
        if (bundle == null) return null
        val phase = JourneyEntryPhase.valueOf(requireNotNull(bundle.getString("phase")))
        if (phase == JourneyEntryPhase.PREPARING) {
            return JourneyEntryState(promptHandled = bundle.getBoolean("promptHandled"))
        }
        val revision = bundle.getLong("revision")
        require(revision >= 0)
        val record = bundle.getString("id")?.let { id ->
            require(id.isNotBlank() && id.length <= 100)
            val time = bundle.getLong("time")
            require(time > 0)
            RecentJourney(
                id,
                JourneyContext.normalize(requireNotNull(bundle.getString("text"))),
                time,
                bundle.getBoolean("ended"),
            )
        }
        val active = if (phase == JourneyEntryPhase.ACTIVE) {
            require(revision > 0 && record != null && !record.ended)
            JourneyContext(record.situationText, revision)
        } else {
            null
        }
        if (phase == JourneyEntryPhase.CONFIRMING_PREVIOUS) require(record != null && !record.ended)
        val persistence = JourneyPersistence.valueOf(
            requireNotNull(bundle.getString("persistence")),
        )
        JourneyEntryState(
            phase,
            active,
            record,
            revision,
            bundle.getBoolean("promptHandled"),
            if (persistence ==
                JourneyPersistence.SAVING
            ) {
                JourneyPersistence.UNCONFIRMED
            } else {
                persistence
            },
            bundle.getString("activation")?.let(JourneyActivation::valueOf),
        )
    }.getOrNull()

    private companion object {
        const val STATE_KEY = "journey.entry.v1"
    }
}
