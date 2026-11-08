package dev.pleosws.sttsample

import ai.pleos.playground.stt.SpeechToText
import ai.pleos.playground.stt.constant.ErrorType
import ai.pleos.playground.stt.constant.Mode
import ai.pleos.playground.stt.listener.OnInitializeListener
import ai.pleos.playground.stt.listener.ResultListener
import android.content.Context
import android.os.Handler
import android.os.Looper
import java.util.Locale

enum class RecognitionPhase {
    STOPPED,
    INITIALIZING,
    READY,
    LISTENING,
    PROCESSING,
    COMPLETE,
    CANCELLED,
    ERROR,
}

data class RecognitionState(
    val phase: RecognitionPhase = RecognitionPhase.STOPPED,
    val text: String = "",
    val inputLevel: Double = 0.0,
    val errorCode: String? = null,
) {
    val isBusy: Boolean get() = phase in
        setOf(
            RecognitionPhase.INITIALIZING,
            RecognitionPhase.LISTENING,
            RecognitionPhase.PROCESSING,
        )
}

/**
 * Main-thread, on-device microphone recognition.
 * A new client isolates each utterance's callbacks.
 */
class PleosSpeechRecognizer(context: Context, private val onState: (RecognitionState) -> Unit = {}) : AutoCloseable {
    private val context = context.applicationContext
    private val handler = Handler(Looper.getMainLooper())
    private var client: SpeechToText? = null
    private var listener: ResultListener? = null
    private var acceptingResults = false
    private var levelUpdatedAt = 0L
    private val timeout = Runnable { fail("TIMEOUT") }
    var state = RecognitionState()
        private set

    fun start() = prepare(false)

    fun recognize() {
        checkMainThread()
        if (state.isBusy) return
        // Never attribute the previous request's late final result to a new request.
        prepare(true)
    }

    private fun prepare(recognize: Boolean) {
        checkMainThread()
        release()
        update(RecognitionState(RecognitionPhase.INITIALIZING))
        handler.postDelayed(timeout, 8_000)
        try {
            val current = SpeechToText(context, Mode.ON_DEVICE)
            client = current
            val events = object : ResultListener {
                private fun deliver(action: () -> Unit) {
                    handler.post { if (client === current && acceptingResults) action() }
                }
                override fun onReady() = Unit
                override fun onStartedRecognition() = Unit
                override fun onUpdated(text: String, completed: Boolean) = deliver {
                    if (completed) {
                        acceptingResults = false
                        handler.removeCallbacks(timeout)
                        runCatching { current.stop() }
                        update(RecognitionState(RecognitionPhase.COMPLETE, text))
                    } else {
                        update(state.copy(text = text))
                    }
                }
                override fun onEndedRecognition() = deliver {
                    // The final result may arrive AFTER this event. Keep the deadline active.
                    update(state.copy(phase = RecognitionPhase.PROCESSING))
                }
                override fun onError(error: ErrorType) = deliver { fail(error.name) }
                override fun onUpdatedEpdData(on: Long, off: Long) = Unit
                override fun onUpdatedRms(rms: Double) = deliver {
                    val now = android.os.SystemClock.elapsedRealtime()
                    if (now - levelUpdatedAt >= 250) {
                        levelUpdatedAt = now
                        update(state.copy(inputLevel = rms))
                    }
                }
            }
            current.initialize(object : OnInitializeListener {
                override fun onSuccess() {
                    handler.post {
                        if (client !== current) return@post
                        try {
                            current.addListener(events)
                            listener = events
                            current.setLocale(Locale.KOREA)
                            handler.removeCallbacks(timeout)
                            if (recognize) {
                                acceptingResults = true
                                update(RecognitionState(RecognitionPhase.LISTENING))
                                handler.postDelayed(timeout, 15_000)
                                current.request()
                            } else {
                                update(RecognitionState(RecognitionPhase.READY))
                            }
                        } catch (error: Exception) {
                            fail(error.javaClass.simpleName)
                        }
                    }
                }
                override fun onFailure(error: ErrorType) {
                    handler.post { if (client === current) fail(error.name) }
                }
            })
        } catch (error: Exception) {
            fail(error.javaClass.simpleName)
        }
    }

    fun stop() {
        checkMainThread()
        release()
        update(RecognitionState(RecognitionPhase.CANCELLED))
    }

    override fun close() {
        checkMainThread()
        release()
        update(RecognitionState())
    }

    private fun fail(code: String) {
        val text = state.text
        release()
        update(RecognitionState(RecognitionPhase.ERROR, text, errorCode = code))
    }

    private fun release() {
        handler.removeCallbacks(timeout)
        acceptingResults = false
        val current = client
        client = null
        if (current != null) {
            runCatching { current.stop() }
            listener?.let { runCatching { current.removeListener(it) } }
            runCatching { current.release() }
        }
        listener = null
    }

    private fun update(value: RecognitionState) {
        state = value
        onState(value)
    }
    private fun checkMainThread() {
        check(Looper.myLooper() == Looper.getMainLooper())
    }
}
