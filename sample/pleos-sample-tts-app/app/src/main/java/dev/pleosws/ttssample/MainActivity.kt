package dev.pleosws.ttssample

import ai.pleos.playground.tts.TextToSpeech
import ai.pleos.playground.tts.constant.ErrorType
import ai.pleos.playground.tts.constant.Mode
import ai.pleos.playground.tts.listener.EventListener
import ai.pleos.playground.tts.listener.OnInitializeListener
import android.app.Activity
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.widget.Button
import android.widget.TextView
import java.util.Locale

/** A single Korean utterance through the Pleos on-device speech service. */
class MainActivity : Activity() {
    private val mainHandler = Handler(Looper.getMainLooper())
    private lateinit var speakButton: Button
    private lateinit var stopButton: Button
    private lateinit var status: TextView
    private var textToSpeech: TextToSpeech? = null
    private var eventListener: EventListener? = null
    private var initialized = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        speakButton = findViewById(R.id.speak_button)
        stopButton = findViewById(R.id.stop_button)
        status = findViewById(R.id.status)

        speakButton.setOnClickListener {
            val client = textToSpeech ?: return@setOnClickListener
            if (!initialized) return@setOnClickListener
            showState(R.string.synthesizing, busy = true)
            try {
                // true completes the utterance; false would leave a streaming request open.
                client.speak(getString(R.string.sample_sentence), true)
                Log.i(TAG, "speak: ko-KR, isFinal=true")
            } catch (error: Exception) {
                showError(R.string.playback_failed, error.javaClass.simpleName, error)
            }
        }
        stopButton.setOnClickListener {
            try {
                textToSpeech?.stop()
                showState(R.string.stopped)
                Log.i(TAG, "stop requested")
            } catch (error: Exception) {
                showError(R.string.playback_failed, error.javaClass.simpleName, error)
            }
        }
    }

    override fun onStart() {
        super.onStart()
        showState(R.string.initializing)
        try {
            val client = TextToSpeech(applicationContext, Mode.ON_DEVICE)
            textToSpeech = client
            val listener = object : EventListener {
                override fun onReady() = update("onReady", R.string.synthesizing, true)
                override fun onStart() = update("onStart", R.string.playing, true)
                override fun onDone() = update("onDone", R.string.done)
                override fun onStop() = update("onStop", R.string.stopped)
                override fun onUpdatedRms(rms: Double) = Unit

                override fun onError(errorType: ErrorType) {
                    mainHandler.post {
                        if (textToSpeech === client) {
                            showError(R.string.playback_failed, errorType.name)
                        }
                    }
                }

                private fun update(event: String, message: Int, busy: Boolean = false) {
                    mainHandler.post {
                        if (textToSpeech === client) {
                            Log.i(TAG, event)
                            showState(message, busy)
                        }
                    }
                }
            }
            client.initialize(object : OnInitializeListener {
                override fun onSuccess() {
                    mainHandler.post {
                        // Ignore a delayed callback belonging to a screen that has stopped.
                        if (textToSpeech !== client) return@post
                        try {
                            client.addEventListener(listener)
                            eventListener = listener
                            client.setLocale(Locale.KOREA)
                            initialized = true
                            showState(R.string.ready)
                            Log.i(TAG, "initialized: ON_DEVICE, ko-KR")
                        } catch (error: Exception) {
                            releaseSpeech()
                            showError(R.string.initialization_failed, error.javaClass.simpleName, error)
                        }
                    }
                }

                override fun onFailure(errorType: ErrorType) {
                    mainHandler.post {
                        if (textToSpeech === client) {
                            releaseSpeech()
                            showError(R.string.initialization_failed, errorType.name)
                        }
                    }
                }
            })
        } catch (error: Exception) {
            releaseSpeech()
            showError(R.string.initialization_failed, error.javaClass.simpleName, error)
        }
    }

    override fun onStop() {
        releaseSpeech()
        super.onStop()
    }

    private fun releaseSpeech() {
        val client = textToSpeech ?: return
        textToSpeech = null
        val wasInitialized = initialized
        initialized = false
        speakButton.isEnabled = false
        stopButton.isEnabled = false
        if (wasInitialized) {
            runCatching { client.stop() }.onFailure { Log.w(TAG, "stop failed", it) }
        }
        eventListener?.let { listener ->
            runCatching { client.removeEventListener(listener) }
                .onFailure { Log.w(TAG, "removeEventListener failed", it) }
        }
        eventListener = null
        runCatching { client.release() }.onFailure { Log.w(TAG, "release failed", it) }
        Log.i(TAG, "released")
    }

    private fun showState(message: Int, busy: Boolean = false) {
        status.setText(message)
        speakButton.isEnabled = initialized && !busy
        stopButton.isEnabled = initialized && busy
    }

    private fun showError(message: Int, detail: String, error: Exception? = null) {
        status.text = getString(message, detail)
        speakButton.isEnabled = initialized
        stopButton.isEnabled = false
        Log.e(TAG, status.text.toString(), error)
    }

    companion object {
        private const val TAG = "PleosTtsSample"
    }
}
