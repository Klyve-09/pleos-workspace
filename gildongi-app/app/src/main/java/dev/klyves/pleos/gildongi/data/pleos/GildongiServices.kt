package dev.klyves.pleos.gildongi.data.pleos

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import dev.klyves.pleos.gildongi.R
import dev.klyves.pleos.gildongi.vehicle.VehiclePresentation
import dev.klyves.pleos.gildongi.vehicle.vehiclePresentation
import dev.klyves.pleos.tts.PlaybackPhase
import dev.klyves.pleos.tts.PlaybackState
import dev.klyves.pleos.tts.PleosSpeechPlayer
import dev.klyves.pleos.vehicle.SignalStatus
import dev.klyves.pleos.vehicle.VehicleMonitor
import dev.klyves.pleos.vehicle.VehicleSnapshot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

data class GildongiServiceState(
    val vehicle: VehicleSnapshot = VehicleSnapshot(),
    val presentation: VehiclePresentation = VehiclePresentation.UNKNOWN,
    val playback: PlaybackState = PlaybackState(),
)

/** Owns foreground vehicle subscriptions and explicitly requested speech output. */
class GildongiServices(
    context: Context,
    onVehicleObservation: (VehicleSnapshot) -> Unit,
    private val onPresentation: (VehiclePresentation) -> Unit,
) : AutoCloseable {
    private val context = context.applicationContext
    private val mutableState = MutableStateFlow(GildongiServiceState())
    val state = mutableState.asStateFlow()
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
    private val player = PleosSpeechPlayer(context) {
        timber.log.Timber.tag("GildongiSpeech").i("phase=%s", it.phase)
        mutableState.value = mutableState.value.copy(playback = it)
        if (!it.isBusy) releaseFocus()
    }
    private val vehicle = VehicleMonitor(context, onVehicleObservation) { snapshot ->
        val presentation = vehiclePresentation(snapshot, SystemClock.elapsedRealtime())
        mutableState.value =
            mutableState.value.copy(vehicle = snapshot, presentation = presentation)
        onPresentation(presentation)
    }

    fun isParked(): Boolean = currentPresentation() == VehiclePresentation.PARKED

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

    internal fun speakRecommendation(
        text: String,
        fromGleo: Boolean = false,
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
            )
            return false
        }
        focus = request
        recommendationStillAllowed = stillAllowed
        player.speak(text, speechAttributes)
        return true
    }

    private fun releaseFocus() {
        recommendationStillAllowed = null
        val request = focus ?: return
        focus = null
        audio.abandonAudioFocusRequest(request)
    }

    fun stopSpeech() {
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
