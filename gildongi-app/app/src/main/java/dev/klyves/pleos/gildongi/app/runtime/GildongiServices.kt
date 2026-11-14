package dev.klyves.pleos.gildongi.app.runtime

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import dev.klyves.pleos.gildongi.BuildConfig
import dev.klyves.pleos.gildongi.R
import dev.klyves.pleos.gildongi.output.policy.VehiclePresentation
import dev.klyves.pleos.gildongi.output.policy.vehicleAdviceAllowed
import dev.klyves.pleos.gildongi.output.policy.vehiclePresentation
import dev.klyves.pleos.gildongi.output.speech.GildongiSpeechOutput
import dev.klyves.pleos.gildongi.output.status.GildongiServiceState
import dev.klyves.pleos.tts.PlaybackPhase
import dev.klyves.pleos.tts.PlaybackState
import dev.klyves.pleos.tts.PleosSpeechPlayer
import dev.klyves.pleos.vehicle.SignalStatus
import dev.klyves.pleos.vehicle.VehicleMonitor
import dev.klyves.pleos.vehicle.VehicleSnapshot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Owns foreground vehicle subscriptions, audio focus and guarded speech playback. */
internal class GildongiServices(
    context: Context,
    onVehicleObservation: (VehicleSnapshot) -> Unit,
    private val onPresentation: (VehiclePresentation) -> Unit,
) : AutoCloseable,
    GildongiSpeechOutput {
    private val context = context.applicationContext
    private val mutableState = MutableStateFlow(GildongiServiceState())
    val state = mutableState.asStateFlow()
    override val isSpeechBusy: Boolean get() = state.value.playback.isBusy
    private var started = false
    private val audio = this.context.getSystemService(AudioManager::class.java)
    private val speechAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()
    private var focus: AudioFocusRequest? = null
    private var focusGeneration = 0L
    private var lastRecommendationReadAt = -2_000L
    private var recommendationStillAllowed: (() -> Boolean)? = null
    private var currentUtterance: String? = null
    private val player = PleosSpeechPlayer(context) { playback ->
        timber.log.Timber.tag("GildongiSpeech").i("phase=%s", playback.phase)
        mutableState.value = mutableState.value.copy(
            playback = playback,
            speechText = currentUtterance.takeIf {
                BuildConfig.DEBUG && playback.phase == PlaybackPhase.PLAYING
            },
        )
        if (!playback.isBusy) releaseFocus()
    }
    private val vehicle = VehicleMonitor(context, true, onVehicleObservation) { snapshot ->
        val presentation = vehiclePresentation(snapshot, SystemClock.elapsedRealtime())
        mutableState.value =
            mutableState.value.copy(vehicle = snapshot, presentation = presentation)
        onPresentation(presentation)
    }

    fun isParked(): Boolean = currentPresentation() == VehiclePresentation.PARKED

    fun canAnnounceVehicleAdvice(): Boolean = started &&
        vehicleAdviceAllowed(vehicle.state, SystemClock.elapsedRealtime())

    internal fun currentPresentation(): VehiclePresentation = if (started) {
        vehiclePresentation(vehicle.state, SystemClock.elapsedRealtime())
    } else {
        VehiclePresentation.UNKNOWN
    }

    fun start() {
        if (started) return
        started = true
        vehicle.start()
    }

    fun permissionsChanged() {
        if (!started) return
        vehicle.stop()
        vehicle.start()
    }

    fun readVehicleStatus() {
        if (!isParked()) return
        val snapshot = mutableState.value.vehicle
        val parts = mutableListOf(context.getString(R.string.vehicle_read_intro))
        snapshot.batteryPercent.takeIf { it.status == SignalStatus.AVAILABLE }?.value?.let {
            parts += context.getString(R.string.vehicle_read_battery, it)
        }
        snapshot.fuelPercent.takeIf { it.status == SignalStatus.AVAILABLE }?.value?.let {
            parts += context.getString(R.string.vehicle_read_fuel, it)
        }
        snapshot.rangeMeters.takeIf { it.status == SignalStatus.AVAILABLE }?.value?.let {
            parts += context.getString(R.string.vehicle_read_range, it / 1000f)
        }
        if (parts.size == 1) parts += context.getString(R.string.vehicle_read_unavailable)
        speak(parts.joinToString(" "))
    }

    fun speakEntryGuidance(text: String) {
        if (!started) return
        timber.log.Timber.tag("GildongiEntry").i("startupGuidanceRequested")
        speak(text)
    }

    override fun speakRecommendation(
        text: String,
        fromGleo: Boolean,
        stillAllowed: () -> Boolean,
    ) {
        val now = SystemClock.elapsedRealtime()
        if (!isParked() ||
            !stillAllowed() ||
            (!fromGleo && now - lastRecommendationReadAt < 2_000)
        ) {
            return
        }
        if (speak(text, stillAllowed) && !fromGleo) lastRecommendationReadAt = now
    }

    internal fun checkRecommendationSpeech() {
        if (recommendationStillAllowed?.invoke() == false) stopSpeech()
    }

    fun speakAutomaticVehicleAdvice(text: String, stillAllowed: () -> Boolean) {
        if (canAnnounceVehicleAdvice() && stillAllowed()) speak(text, stillAllowed)
    }

    private fun speak(text: String, stillAllowed: (() -> Boolean)? = null): Boolean {
        if (!started || focus != null || text.isBlank()) return false
        val generation = ++focusGeneration
        val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
            .setAudioAttributes(speechAttributes)
            .setWillPauseWhenDucked(true)
            .setOnAudioFocusChangeListener({ change ->
                if (focus != null && focusGeneration == generation && change < 0) stopSpeech()
            }, Handler(Looper.getMainLooper()))
            .build()
        if (audio.requestAudioFocus(request) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
            mutableState.value = mutableState.value.copy(
                playback = PlaybackState(PlaybackPhase.ERROR, "AUDIO_FOCUS_DENIED"),
                speechText = null,
            )
            return false
        }
        focus = request
        recommendationStillAllowed = stillAllowed
        currentUtterance = text.trim().takeIf { BuildConfig.DEBUG }
        player.speak(text, speechAttributes)
        return true
    }

    private fun releaseFocus() {
        currentUtterance = null
        recommendationStillAllowed = null
        val request = focus ?: return
        focus = null
        audio.abandonAudioFocusRequest(request)
    }

    override fun stopSpeech() {
        player.stop()
    }

    fun stop() {
        if (!started) return
        started = false
        player.close()
        vehicle.stop()
    }

    override fun close() {
        stop()
        vehicle.close()
    }
}
