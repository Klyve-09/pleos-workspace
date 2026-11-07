package dev.klyves.pleos.gildongi.ui.cards

import androidx.a2ui.compose.runtime.A2uiMessageParser
import androidx.a2ui.compose.ui.A2uiMessageProcessor
import androidx.a2ui.model.catalog.functions.A2uiLocaleProvider
import androidx.a2ui.model.processor.processInput
import androidx.a2ui.model.protocol.A2uiClientErrorMessage
import androidx.compose.material3.a2ui.catalog.MaterialA2uiBasicCatalogV1Defaults
import androidx.compose.material3.a2ui.catalog.materialA2uiBasicCatalogV1
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import timber.log.Timber

/** Retained A2UI welcome renderer; the Home preview owns its own presentation state. */
class WelcomeCardViewModel : ViewModel() {
    // The initial catalog is text-only. Media and external URL actions are not used by our cards.
    private val catalog = materialA2uiBasicCatalogV1(
        image = MaterialA2uiBasicCatalogV1Defaults.image { _, _, _, _, _ -> },
        video = MaterialA2uiBasicCatalogV1Defaults.video { _, _, _ -> },
        audioPlayer = MaterialA2uiBasicCatalogV1Defaults.audioPlayer { _, _, _, _ -> },
        urlOpener = {},
        messageFormatter = { pattern, _, _ -> pattern },
        localeProvider = A2uiLocaleProvider.Default,
    )
    private val processor = A2uiMessageProcessor(catalogs = listOf(catalog))
    private val parser = A2uiMessageParser()
    private val _hasRenderingError = MutableStateFlow(false)

    val surfaces = processor.activeSurfaces
    val hasRenderingError = _hasRenderingError.asStateFlow()

    init {
        viewModelScope.launch(Dispatchers.Default) { processor.collectMessages() }
        viewModelScope.launch {
            processor.outboundEvents.collect { message ->
                if (message is A2uiClientErrorMessage) {
                    Timber.tag(TAG).e("Card rendering failed.")
                    _hasRenderingError.value = true
                }
            }
        }
        processMessage(WelcomeCardMessages.createSurface())
    }

    // Compose supplies localized text again when the app language changes.
    fun updateWelcomeText(title: String, body: String) {
        processMessage(WelcomeCardMessages.updateText(title, body))
    }

    private fun processMessage(message: String) {
        runCatching {
            processor.processInput(parser, message)
        }.onFailure {
            Timber.tag(TAG).e(it, "Could not prepare the welcome card.")
            _hasRenderingError.value = true
        }
    }

    private companion object {
        const val TAG = "GildongiCards"
    }
}
