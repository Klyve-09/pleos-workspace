package dev.klyves.pleos.tts

import ai.pleos.playground.tts.TextToSpeech
import ai.pleos.playground.tts.constant.ErrorType
import ai.pleos.playground.tts.constant.Mode
import ai.pleos.playground.tts.listener.EventListener
import ai.pleos.playground.tts.listener.OnInitializeListener
import android.content.Context
import android.os.Handler
import android.os.Looper
import java.util.Locale

enum class PlaybackPhase {
    STOPPED,
    INITIALIZING,
    READY,
    SYNTHESIZING,
    PLAYING,
    COMPLETE,
    ERROR,
}
data class PlaybackState(val phase: PlaybackPhase = PlaybackPhase.STOPPED, val errorCode: String? = null) {
    val isBusy: Boolean get() = phase in
        setOf(PlaybackPhase.INITIALIZING, PlaybackPhase.SYNTHESIZING, PlaybackPhase.PLAYING)
}

/**
 * Main-thread, on-device speech output.
 * Text selection and interruption policy belong to the app.
 */
class PleosSpeechPlayer(context: Context, private val onState: (PlaybackState) -> Unit = {}) : AutoCloseable {
    private val context = context.applicationContext
    private val handler = Handler(Looper.getMainLooper())
    private var client: TextToSpeech? = null
    private var listener: EventListener? = null
    private val timeout = Runnable { fail("TIMEOUT") }
    var state = PlaybackState()
        private set

    fun start() = prepare(null)

    fun speak(text: String) {
        checkMainThread()
        val utterance = text.trim()
        if (utterance.isEmpty()) return
        prepare(utterance)
    }

    private fun prepare(text: String?) {
        checkMainThread()
        release()
        update(PlaybackState(PlaybackPhase.INITIALIZING))
        handler.postDelayed(timeout, 8_000)
        try {
            val current = TextToSpeech(context, Mode.ON_DEVICE)
            client = current
            val events = object : EventListener {
                private fun deliver(phase: PlaybackPhase) {
                    handler.post {
                        if (client !== current) return@post
                        if (phase == PlaybackPhase.COMPLETE ||
                            phase == PlaybackPhase.STOPPED
                        ) {
                            handler.removeCallbacks(timeout)
                        }
                        update(PlaybackState(phase))
                    }
                }
                override fun onReady() = deliver(PlaybackPhase.SYNTHESIZING)
                override fun onStart() = deliver(PlaybackPhase.PLAYING)
                override fun onDone() = deliver(PlaybackPhase.COMPLETE)
                override fun onStop() = deliver(PlaybackPhase.STOPPED)
                override fun onUpdatedRms(rms: Double) = Unit
                override fun onError(error: ErrorType) {
                    handler.post { if (client === current) fail(error.name) }
                }
            }
            current.initialize(object : OnInitializeListener {
                override fun onSuccess() {
                    handler.post {
                        if (client !== current) return@post
                        try {
                            current.addEventListener(events)
                            listener = events
                            current.setLocale(Locale.KOREA)
                            handler.removeCallbacks(timeout)
                            if (text == null) {
                                update(PlaybackState(PlaybackPhase.READY))
                            } else {
                                update(PlaybackState(PlaybackPhase.SYNTHESIZING))
                                handler.postDelayed(timeout, 60_000)
                                current.speak(text, true)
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
        update(PlaybackState())
    }
    override fun close() = stop()

    private fun fail(code: String) {
        release()
        update(PlaybackState(PlaybackPhase.ERROR, code))
    }
    private fun release() {
        handler.removeCallbacks(timeout)
        val current = client
        client = null
        if (current != null) {
            runCatching { current.stop() }
            listener?.let { runCatching { current.removeEventListener(it) } }
            runCatching { current.release() }
        }
        listener = null
    }
    private fun update(value: PlaybackState) {
        state = value
        onState(value)
    }
    private fun checkMainThread() {
        check(Looper.myLooper() == Looper.getMainLooper())
    }
}
