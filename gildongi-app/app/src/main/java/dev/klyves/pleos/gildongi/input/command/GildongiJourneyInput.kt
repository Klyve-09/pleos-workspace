package dev.klyves.pleos.gildongi.input.command

import dev.klyves.pleos.gildongi.context.journey.JourneyContext
import dev.klyves.pleos.gildongi.context.journey.JourneyEntryState
import kotlinx.coroutines.flow.StateFlow

enum class ContinueFailure { NONE, READ_FAILED, SUPERSEDED }

/** Entry commands shared by input adapters, independent of the Activity and its ViewModel. */
interface GildongiJourneyInput {
    val state: StateFlow<JourneyEntryState>

    fun receivedGleoRequest()
    fun dismissStartupPrompt()
    fun applySituation(text: String): JourneyContext
    fun continueJourney(onResult: (JourneyContext?, ContinueFailure) -> Unit)
}
