package dev.klyves.pleos.a2ui

import androidx.a2ui.compose.runtime.A2uiMessageParser
import androidx.a2ui.compose.ui.A2uiCatalog
import androidx.a2ui.compose.ui.A2uiMessageProcessor
import androidx.a2ui.model.processor.processInput
import androidx.a2ui.model.protocol.A2uiClientErrorMessage
import androidx.a2ui.model.protocol.A2uiClientEventMessage
import androidx.annotation.MainThread
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.isActive
import org.json.JSONArray
import org.json.JSONObject

/** One host-owned rendering lifetime. Call on the main thread; close when the screen leaves. */
@MainThread
class PleosA2uiSession(val catalog: A2uiCatalog, parentScope: CoroutineScope) : AutoCloseable {
    private val scope = CoroutineScope(parentScope.coroutineContext + SupervisorJob(parentScope.coroutineContext[Job]))
    private val processor = A2uiMessageProcessor(catalogs = listOf(catalog))
    private val parser = A2uiMessageParser()
    private val submittedSurfaces = mutableSetOf<String>()
    private val actionChannel = Channel<A2uiClientEventMessage>(Channel.BUFFERED)
    private val failure = MutableStateFlow(false)
    private var closed = false

    val surfaces = processor.activeSurfaces
    val hasError = failure.asStateFlow()
    /** Single consumer. No business action is executed by this library. */
    val actions = actionChannel.receiveAsFlow()

    init {
        scope.launch(Dispatchers.Default) { processor.collectMessages() }
        scope.launch {
            processor.outboundEvents.collect { event ->
                when (event) {
                    is A2uiClientErrorMessage -> failure.value = true
                    is A2uiClientEventMessage -> actionChannel.send(event)
                }
            }
        }
    }

    /** Parses and queues one complete JSON message. JSONL framing belongs to the transport. */
    fun submit(message: String): Boolean {
        if (closed || !scope.isActive) return false
        return runCatching {
            val envelope = JSONObject(message)
            require(envelope.opt("version") == PleosA2uiProtocol.Version) {
                "Unsupported A2UI protocol version."
            }
            processor.processInput(parser, message)
            envelope.optJSONObject("createSurface")?.optString("surfaceId")?.let { submittedSurfaces += it }
            envelope.optJSONObject("deleteSurface")?.optString("surfaceId")?.let { submittedSurfaces -= it }
        }
            .onFailure { failure.value = true }
            .isSuccess
    }

    /** Creates once, then updates data and components in protocol order without replacing the session. */
    fun setSurface(surfaceId: String, components: JSONArray, data: JSONObject = JSONObject()): Boolean {
        if (closed) return false
        if (surfaceId !in submittedSurfaces && !submit(PleosA2uiProtocol.createSurface(surfaceId, catalog.id))) return false
        return submit(PleosA2uiProtocol.updateData(surfaceId, data)) &&
            submit(PleosA2uiProtocol.updateComponents(surfaceId, components))
    }

    fun deleteSurface(surfaceId: String): Boolean {
        if (closed || surfaceId !in submittedSurfaces) return false
        return submit(PleosA2uiProtocol.deleteSurface(surfaceId))
    }

    override fun close() {
        if (closed) return
        closed = true
        scope.cancel()
        actionChannel.cancel()
        submittedSurfaces.clear()
    }
}
