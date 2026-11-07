package dev.pleosws.ttssample

import android.app.Activity
import android.os.Bundle
import android.util.Log
import android.widget.Button
import android.widget.TextView
import dev.klyves.pleos.tts.PleosSpeechPlayer
import dev.klyves.pleos.tts.PlaybackPhase
import dev.klyves.pleos.tts.PlaybackState

class MainActivity : Activity() {
    private lateinit var speech: PleosSpeechPlayer
    private lateinit var speakButton: Button
    private lateinit var stopButton: Button
    private lateinit var status: TextView
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        setContentView(R.layout.activity_main)
        speakButton = findViewById(R.id.speak_button)
        stopButton = findViewById(R.id.stop_button)
        status = findViewById(R.id.status)
        speech = PleosSpeechPlayer(applicationContext, ::render)
        speakButton.setOnClickListener { speech.speak(getString(R.string.sample_sentence)) }
        stopButton.setOnClickListener { speech.stop() }
    }
    override fun onStart() { super.onStart(); speech.start() }
    override fun onStop() { speech.close(); super.onStop() }
    private fun render(state: PlaybackState) {
        status.text = when (state.phase) {
            PlaybackPhase.INITIALIZING -> getString(R.string.initializing)
            PlaybackPhase.READY -> getString(R.string.ready)
            PlaybackPhase.SYNTHESIZING -> getString(R.string.synthesizing)
            PlaybackPhase.PLAYING -> getString(R.string.playing)
            PlaybackPhase.COMPLETE -> getString(R.string.done)
            PlaybackPhase.ERROR -> getString(R.string.playback_failed, state.errorCode)
            else -> getString(R.string.stopped)
        }
        speakButton.isEnabled = !state.isBusy
        stopButton.isEnabled = state.isBusy
        Log.i("PleosTtsSample", "phase=${state.phase}")
    }
}
