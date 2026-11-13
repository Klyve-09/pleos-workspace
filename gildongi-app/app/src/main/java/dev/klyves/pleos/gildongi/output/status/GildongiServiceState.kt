package dev.klyves.pleos.gildongi.output.status

import dev.klyves.pleos.gildongi.output.policy.VehiclePresentation
import dev.klyves.pleos.tts.PlaybackState
import dev.klyves.pleos.vehicle.VehicleSnapshot

data class GildongiServiceState(
    val vehicle: VehicleSnapshot = VehicleSnapshot(),
    val presentation: VehiclePresentation = VehiclePresentation.UNKNOWN,
    val playback: PlaybackState = PlaybackState(),
    /** The current app TTS utterance while PLAYING; populated only in debug builds. */
    val speechText: String? = null,
)
