package dev.klyves.pleos.gildongi.data.pleos

import android.content.Context
import android.os.SystemClock
import dev.klyves.pleos.gildongi.R
import dev.klyves.pleos.gildongi.vehicle.VehiclePresentation
import dev.klyves.pleos.gildongi.vehicle.vehiclePresentation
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
    private val player = PleosSpeechPlayer(context) {
        timber.log.Timber.tag("GildongiSpeech").i("phase=%s", it.phase)
        mutableState.value = mutableState.value.copy(playback = it)
    }
    private val vehicle = VehicleMonitor(context, onVehicleObservation) { snapshot ->
        val presentation = vehiclePresentation(snapshot, SystemClock.elapsedRealtime())
        mutableState.value =
            mutableState.value.copy(vehicle = snapshot, presentation = presentation)
        onPresentation(presentation)
    }

    fun isParked(): Boolean = started &&
        vehiclePresentation(vehicle.state, SystemClock.elapsedRealtime()) ==
        VehiclePresentation.PARKED

    fun start() {
        if (started) return
        started = true
        vehicle.start()
        player.start()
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
        player.speak(parts.joinToString(" "))
    }

    fun speakEntryGuidance(text: String) {
        if (!started) return
        timber.log.Timber.tag("GildongiEntry").i("startupGuidanceRequested")
        player.speak(text)
    }

    internal fun speakRecommendation(text: String) {
        if (isParked() && !mutableState.value.playback.isBusy) player.speak(text)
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
