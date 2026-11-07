package dev.klyves.pleos.gildongi.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.klyves.pleos.designsystem.components.actions.PleosButton
import dev.klyves.pleos.gildongi.R
import dev.klyves.pleos.gildongi.data.pleos.GildongiServiceState
import dev.klyves.pleos.gildongi.vehicle.VehiclePresentation
import dev.klyves.pleos.tts.PlaybackPhase
import dev.klyves.pleos.vehicle.SignalStatus
import dev.klyves.pleos.vehicle.VehicleSignal

@Composable
internal fun VehicleStatusPanel(
    state: GildongiServiceState,
    onPermission: () -> Unit,
    onRead: () -> Unit,
    onStop: () -> Unit,
    onVoice: () -> Unit,
) {
    val vehicle = state.vehicle
    val parked = state.presentation == VehiclePresentation.PARKED
    Column(
        Modifier.fillMaxWidth().testTag("vehicle-status"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            stringResource(
                when (state.presentation) {
                    VehiclePresentation.PARKED -> R.string.vehicle_parked
                    VehiclePresentation.MOVING -> R.string.vehicle_moving
                    VehiclePresentation.SIGNAL_WAIT -> R.string.vehicle_signal_wait
                    VehiclePresentation.RESTRICTED -> R.string.vehicle_restricted
                    VehiclePresentation.UNKNOWN -> R.string.vehicle_unknown
                },
            ),
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.testTag("vehicle-scene"),
        )
        Text(
            stringResource(
                R.string.vehicle_metrics,
                percent(vehicle.batteryPercent),
                percent(vehicle.fuelPercent),
                vehicle.rangeMeters.takeIf { it.status == SignalStatus.AVAILABLE }?.value?.let {
                    stringResource(R.string.vehicle_kilometers, it / 1000f)
                } ?: stringResource(R.string.vehicle_no_data),
            ),
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.testTag("vehicle-metrics"),
        )
        if (vehicle.speedMetersPerSecond.status == SignalStatus.PERMISSION_REQUIRED ||
            vehicle.rangeMeters.status == SignalStatus.PERMISSION_REQUIRED
        ) {
            PleosButton(
                text = stringResource(R.string.vehicle_permission),
                onClick = onPermission,
                modifier = Modifier.testTag("vehicle-permission"),
            )
        }
        if (parked) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PleosButton(
                    text = stringResource(R.string.vehicle_read),
                    onClick = onRead,
                    enabled =
                    !state.playback.isBusy && !state.recognition.isBusy && !state.interpreting,
                    modifier = Modifier.testTag("read-vehicle"),
                )
                PleosButton(
                    text = stringResource(R.string.voice_command),
                    onClick = onVoice,
                    enabled = !state.recognition.isBusy && !state.interpreting,
                    modifier = Modifier.testTag("voice-command"),
                )

                if (state.playback.isBusy || state.recognition.isBusy || state.interpreting) {
                    PleosButton(
                        text = stringResource(R.string.voice_stop),
                        onClick = onStop,
                        modifier = Modifier.testTag("stop-speech"),
                    )
                }
            }
            if (state.commandsAvailable) {
                val commandHint = if (state.recommendationAvailable) {
                    R.string.voice_commands_ready
                } else {
                    R.string.voice_summary_ready
                }
                Text(
                    stringResource(commandHint),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            if (state.recognition.text.isNotBlank()) {
                Text(
                    state.recognition.text,
                    modifier = Modifier.testTag("recognized-speech"),
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 2,
                )
            }
            val status = when {
                state.interpreting -> R.string.voice_interpreting
                state.recognition.isBusy -> R.string.voice_listening
                state.recognition.errorCode != null -> R.string.voice_error
                else -> when (state.playback.phase) {
                    PlaybackPhase.INITIALIZING,
                    PlaybackPhase.SYNTHESIZING,
                    -> R.string.voice_preparing
                    PlaybackPhase.PLAYING -> R.string.voice_playing
                    PlaybackPhase.COMPLETE -> R.string.voice_complete
                    PlaybackPhase.ERROR -> R.string.voice_error
                    else -> R.string.voice_idle
                }
            }
            Text(
                stringResource(status),
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.testTag("speech-status"),
            )
        }
        if (!parked && state.playback.isBusy) {
            PleosButton(
                text = stringResource(R.string.voice_stop),
                onClick = onStop,
                modifier = Modifier.testTag("stop-speech"),
            )
        }
    }
}

@Composable
private fun percent(signal: VehicleSignal<Int>): String =
    signal.takeIf { it.status == SignalStatus.AVAILABLE }?.value?.let {
        stringResource(R.string.vehicle_percent, it)
    } ?: stringResource(R.string.vehicle_no_data)
