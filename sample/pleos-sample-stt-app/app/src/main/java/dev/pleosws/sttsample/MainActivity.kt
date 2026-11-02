package dev.pleosws.sttsample

import ai.pleos.playground.stt.SpeechToText
import ai.pleos.playground.stt.constant.ErrorType
import ai.pleos.playground.stt.constant.Mode
import ai.pleos.playground.stt.listener.OnInitializeListener
import ai.pleos.playground.stt.listener.ResultListener
import android.app.Activity
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.widget.Button
import android.widget.TextView
import java.util.Locale

/** Korean microphone recognition through the Pleos on-device speech service. */
class MainActivity : Activity() {
    private val mainHandler = Handler(Looper.getMainLooper())
    private lateinit var startButton: Button
    private lateinit var stopButton: Button
    private lateinit var result: TextView
    private lateinit var status: TextView
    private lateinit var inputLevel: TextView
    private var speechToText: SpeechToText? = null
    private var resultListener: ResultListener? = null
    private var initialized = false
    private var recognizing = false
    private var finalResult = false
    private var endMessage = R.string.no_result
    private var lastLevelUpdate = 0L
    private val timeout = Runnable { stopRecognition(R.string.timed_out) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        startButton = findViewById(R.id.start_button)
        stopButton = findViewById(R.id.stop_button)
        result = findViewById(R.id.result)
        status = findViewById(R.id.status)
        inputLevel = findViewById(R.id.input_level)
        inputLevel.text = getString(R.string.input_level, 0.0)
        startButton.setOnClickListener { startRecognition() }
        stopButton.setOnClickListener { stopRecognition(R.string.stopped) }
    }

    override fun onStart() {
        super.onStart()
        showState(R.string.initializing)
        try {
            val client = SpeechToText(applicationContext, Mode.ON_DEVICE)
            speechToText = client
            val listener = object : ResultListener {
                private fun onCurrentSession(action: () -> Unit) {
                    mainHandler.post { if (speechToText === client) action() }
                }

                override fun onReady() = onCurrentSession {
                    Log.i(TAG, "onReady")
                    if (recognizing) showState(R.string.listening)
                }

                override fun onStartedRecognition() = onCurrentSession {
                    Log.i(TAG, "onStartedRecognition")
                    if (recognizing) showState(R.string.listening)
                }

                override fun onUpdated(stt: String, completed: Boolean) = onCurrentSession {
                    result.text = stt
                    Log.i(TAG, "onUpdated completed=$completed text=$stt")
                    if (completed) {
                        finalResult = true
                        stopRecognition(R.string.done)
                    } else if (recognizing) {
                        showState(R.string.partial)
                    }
                }

                override fun onEndedRecognition() = onCurrentSession {
                    mainHandler.removeCallbacks(timeout)
                    recognizing = false
                    Log.i(TAG, "onEndedRecognition")
                    showState(when {
                        finalResult -> R.string.done
                        endMessage != R.string.no_result -> endMessage
                        result.text.isNotBlank() -> R.string.ended
                        else -> R.string.no_result
                    })
                }

                override fun onError(errorType: ErrorType) = onCurrentSession {
                    mainHandler.removeCallbacks(timeout)
                    recognizing = false
                    showError(R.string.recognition_failed, errorType.name)
                }

                override fun onUpdatedEpdData(on: Long, off: Long) = Unit

                override fun onUpdatedRms(rms: Double) = onCurrentSession {
                    val now = SystemClock.elapsedRealtime()
                    if (recognizing && now - lastLevelUpdate >= 250L) {
                        inputLevel.text = getString(R.string.input_level, rms)
                        lastLevelUpdate = now
                    }
                }
            }
            client.initialize(object : OnInitializeListener {
                override fun onSuccess() {
                    mainHandler.post {
                        if (speechToText !== client) return@post
                        try {
                            client.addListener(listener)
                            resultListener = listener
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
                        if (speechToText === client) {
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

    private fun startRecognition() {
        val client = speechToText ?: return
        if (!initialized || recognizing) return
        result.text = ""
        inputLevel.text = getString(R.string.input_level, 0.0)
        finalResult = false
        endMessage = R.string.no_result
        recognizing = true
        showState(R.string.listening)
        try {
            client.request()
            mainHandler.postDelayed(timeout, 15_000L)
            Log.i(TAG, "request: ko-KR, microphone, timeout=15s")
        } catch (error: Exception) {
            recognizing = false
            showError(R.string.recognition_failed, error.javaClass.simpleName, error)
        }
    }

    private fun stopRecognition(message: Int) {
        mainHandler.removeCallbacks(timeout)
        endMessage = message
        if (recognizing) {
            recognizing = false
            try {
                speechToText?.stop()
                Log.i(TAG, "stop requested")
            } catch (error: Exception) {
                showError(R.string.recognition_failed, error.javaClass.simpleName, error)
                return
            }
        }
        showState(message)
    }

    override fun onStop() {
        releaseSpeech()
        super.onStop()
    }

    private fun releaseSpeech() {
        mainHandler.removeCallbacks(timeout)
        val client = speechToText ?: return
        speechToText = null
        val wasInitialized = initialized
        initialized = false
        recognizing = false
        startButton.isEnabled = false
        stopButton.isEnabled = false
        if (wasInitialized) {
            runCatching { client.stop() }.onFailure { Log.w(TAG, "stop failed", it) }
        }
        resultListener?.let { listener ->
            runCatching { client.removeListener(listener) }
                .onFailure { Log.w(TAG, "removeListener failed", it) }
        }
        resultListener = null
        runCatching { client.release() }.onFailure { Log.w(TAG, "release failed", it) }
        Log.i(TAG, "released")
    }

    private fun showState(message: Int) {
        status.setText(message)
        startButton.isEnabled = initialized && !recognizing
        stopButton.isEnabled = initialized && recognizing
    }

    private fun showError(message: Int, detail: String, error: Exception? = null) {
        status.text = getString(message, detail)
        startButton.isEnabled = initialized && !recognizing
        stopButton.isEnabled = initialized && recognizing
        Log.e(TAG, status.text.toString(), error)
    }

    companion object {
        private const val TAG = "PleosSttSample"
    }
}
