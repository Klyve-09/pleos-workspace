package dev.klyves.pleos.gildongi.journey

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** The current Activity task owns one context, restored with Android's saved task state. */
class JourneyContextViewModel(private val savedState: SavedStateHandle) : ViewModel() {
    private val context = MutableStateFlow(
        (savedState.get<Any>(TEXT_KEY) as? String)?.let { text ->
            val revision = savedState.get<Any>(REVISION_KEY) as? Long
            if (revision != null && revision > 0) {
                runCatching { JourneyContext(JourneyContext.normalize(text), revision) }.getOrNull()
            } else {
                null
            }
        },
    )
    val current = context.asStateFlow()

    fun applySituation(text: String): JourneyContext {
        val normalized = JourneyContext.normalize(text)
        val next = JourneyContext(normalized, (context.value?.revision ?: 0L) + 1L)
        savedState[TEXT_KEY] = next.situationText
        savedState[REVISION_KEY] = next.revision
        context.value = next
        return next
    }

    private companion object {
        const val TEXT_KEY = "journeyContext.appliedText"
        const val REVISION_KEY = "journeyContext.revision"
    }
}
