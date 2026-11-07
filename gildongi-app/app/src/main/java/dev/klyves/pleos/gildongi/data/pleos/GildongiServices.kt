package dev.klyves.pleos.gildongi.data.pleos

import android.content.Context
import android.os.SystemClock
import dev.klyves.pleos.gildongi.BuildConfig
import dev.klyves.pleos.gildongi.R
import dev.klyves.pleos.gildongi.vehicle.VehiclePresentation
import dev.klyves.pleos.gildongi.vehicle.vehiclePresentation
import dev.klyves.pleos.gildongi.voice.JevVoiceClient
import dev.klyves.pleos.gildongi.voice.VoiceCommand
import dev.klyves.pleos.gildongi.voice.VoiceCommandEvent
import dev.klyves.pleos.stt.PleosSpeechRecognizer
import dev.klyves.pleos.stt.RecognitionPhase
import dev.klyves.pleos.stt.RecognitionState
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
    val recognition: RecognitionState = RecognitionState(),
    val commandsAvailable: Boolean = false,
    val recommendationAvailable: Boolean = true,
    val interpreting: Boolean = false,
    val commandEvent: VoiceCommandEvent? = null,
)

/** Foreground owners; only a final transcript and a validated relay choice can execute a command. */
class GildongiServices(context: Context) : AutoCloseable {
    private val context = context.applicationContext
    private val mutableState = MutableStateFlow(GildongiServiceState())
    val state = mutableState.asStateFlow()
    private var started = false
    private var voiceGeneration = 0L
    private var voiceRequested = false
    private val relay = JevVoiceClient(BuildConfig.JEV_RELAY_URL)
    private val player = PleosSpeechPlayer(context) {
        mutableState.value = mutableState.value.copy(playback = it)
    }
    private val recognizer = PleosSpeechRecognizer(context, ::recognitionChanged)
    private val vehicle = VehicleMonitor(context) { snapshot ->
        val presentation = vehiclePresentation(snapshot, SystemClock.elapsedRealtime())
        if (presentation != VehiclePresentation.PARKED &&
            (mutableState.value.recognition.isBusy || mutableState.value.interpreting)
        ) {
            cancelCommand()
        }
        mutableState.value =
            mutableState.value.copy(vehicle = snapshot, presentation = presentation)
    }

    fun start() {
        if (started) return
        started = true
        mutableState.value = mutableState.value.copy(commandsAvailable = false)
        vehicle.start()
        player.start()
        relay.checkAvailability { available ->
            if (started) {
                mutableState.value =
                    mutableState.value.copy(commandsAvailable = available)
            }
        }
    }

    fun setRecommendationAvailable(available: Boolean) {
        mutableState.value = mutableState.value.copy(recommendationAvailable = available)
    }

    fun permissionsChanged() {
        if (!started) return
        vehicle.stop()
        vehicle.start()
    }

    fun readVehicleStatus() {
        if (!started || mutableState.value.presentation != VehiclePresentation.PARKED) return
        recognizer.stop()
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

    fun stopSpeech() {
        cancelCommand()
        player.stop()
    }

    private fun cancelCommand() {
        voiceGeneration++
        voiceRequested = false
        relay.cancel()
        recognizer.stop()
        mutableState.value = mutableState.value.copy(interpreting = false)
    }

    private fun recognitionChanged(recognition: RecognitionState) {
        mutableState.value = mutableState.value.copy(recognition = recognition)
        if (recognition.phase == RecognitionPhase.ERROR) voiceRequested = false
        if (recognition.phase != RecognitionPhase.COMPLETE || !voiceRequested) return
        voiceRequested = false
        if (recognition.text.isBlank()) return
        val generation = voiceGeneration
        mutableState.value = mutableState.value.copy(interpreting = true)
        val commands = if (mutableState.value.recommendationAvailable) {
            setOf(VoiceCommand.READ_SUMMARY, VoiceCommand.SKIP, VoiceCommand.CLOSE_CARD)
        } else {
            setOf(VoiceCommand.READ_SUMMARY)
        }
        relay.interpret(recognition.text, commands) { command ->
            if (!started ||
                generation != voiceGeneration ||
                mutableState.value.presentation != VehiclePresentation.PARKED
            ) {
                return@interpret
            }
            mutableState.value = mutableState.value.copy(interpreting = false)
            when (command) {
                VoiceCommand.READ_SUMMARY -> readVehicleStatus()
                VoiceCommand.SKIP, VoiceCommand.CLOSE_CARD -> {
                    mutableState.value = mutableState.value.copy(
                        commandEvent = VoiceCommandEvent(
                            SystemClock.elapsedRealtimeNanos(),
                            command,
                        ),
                    )
                }
                VoiceCommand.UNKNOWN -> player.speak(
                    context.getString(R.string.voice_command_unknown),
                )
                null -> {
                    mutableState.value = mutableState.value.copy(commandsAvailable = false)
                    player.speak(context.getString(R.string.voice_commands_unavailable))
                }
            }
        }
    }

    fun requestVoiceCommand() {
        if (!started || mutableState.value.presentation != VehiclePresentation.PARKED) return
        cancelCommand()
        player.stop()
        if (!mutableState.value.commandsAvailable) {
            player.speak(context.getString(R.string.voice_commands_unavailable))
            relay.checkAvailability { available ->
                if (started) {
                    mutableState.value =
                        mutableState.value.copy(commandsAvailable = available)
                }
            }
        } else {
            voiceRequested = true
            recognizer.recognize()
        }
    }

    fun stop() {
        if (!started) return
        started = false
        cancelCommand()
        recognizer.close()
        player.close()
        vehicle.stop()
        mutableState.value = mutableState.value.copy(commandsAvailable = false, commandEvent = null)
    }

    override fun close() {
        stop()
        vehicle.close()
        relay.close()
    }
}
