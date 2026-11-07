package dev.pleosws.sttsample

import android.app.Activity
import android.os.Bundle
import android.util.Log
import android.widget.Button
import android.widget.TextView
import dev.klyves.pleos.stt.PleosSpeechRecognizer
import dev.klyves.pleos.stt.RecognitionPhase
import dev.klyves.pleos.stt.RecognitionState

class MainActivity : Activity() {
    private lateinit var speech: PleosSpeechRecognizer
    private lateinit var startButton: Button
    private lateinit var stopButton: Button
    private lateinit var result: TextView
    private lateinit var status: TextView
    private lateinit var inputLevel: TextView

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        setContentView(R.layout.activity_main)
        startButton = findViewById(R.id.start_button)
        stopButton = findViewById(R.id.stop_button)
        result = findViewById(R.id.result)
        status = findViewById(R.id.status)
        inputLevel = findViewById(R.id.input_level)
        speech = PleosSpeechRecognizer(applicationContext, ::render)
        startButton.setOnClickListener { speech.recognize() }
        stopButton.setOnClickListener { speech.stop() }
    }

    override fun onStart() { super.onStart(); speech.start() }
    override fun onStop() { speech.close(); super.onStop() }

    private fun render(state: RecognitionState) {
        result.text = state.text
        inputLevel.text = getString(R.string.input_level, state.inputLevel)
        status.text = when (state.phase) {
            RecognitionPhase.INITIALIZING -> getString(R.string.initializing)
            RecognitionPhase.READY -> getString(R.string.ready)
            RecognitionPhase.LISTENING -> getString(if (state.text.isEmpty()) R.string.listening else R.string.partial)
            RecognitionPhase.PROCESSING -> getString(R.string.ended)
            RecognitionPhase.COMPLETE -> getString(R.string.done)
            RecognitionPhase.ERROR -> getString(R.string.recognition_failed, state.errorCode)
            else -> getString(R.string.stopped)
        }
        startButton.isEnabled = !state.isBusy && state.phase != RecognitionPhase.STOPPED
        stopButton.isEnabled = state.isBusy
        // Transcripts stay on screen and are not written to Logcat.
        Log.i("PleosSttSample", "phase=${state.phase} final=${state.phase == RecognitionPhase.COMPLETE}")
    }
}
