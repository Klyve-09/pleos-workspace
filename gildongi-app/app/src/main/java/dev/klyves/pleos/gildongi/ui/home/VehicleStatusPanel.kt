package dev.klyves.pleos.gildongi.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.klyves.pleos.designsystem.components.actions.PleosButton
import dev.klyves.pleos.designsystem.theme.PleosTheme
import dev.klyves.pleos.gildongi.R
import dev.klyves.pleos.gildongi.output.policy.VehiclePresentation
import dev.klyves.pleos.gildongi.output.presentation.label
import dev.klyves.pleos.gildongi.output.status.GildongiServiceState
import dev.klyves.pleos.gildongi.ui.components.HomeGlyph
import dev.klyves.pleos.gildongi.ui.components.HomeGlyphType
import dev.klyves.pleos.tts.PlaybackPhase
import dev.klyves.pleos.vehicle.SignalStatus
import dev.klyves.pleos.vehicle.VehicleGear
import dev.klyves.pleos.vehicle.VehicleSignal

@Composable
internal fun VehicleStatusPanel(state: GildongiServiceState, modifier: Modifier) {
    FlowRow(
        modifier.testTag("vehicle-status"),
        horizontalArrangement = Arrangement.spacedBy(28.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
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
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.testTag("vehicle-scene"),
        )
        VehicleEnergyMetrics(state)
    }
}

@Composable
internal fun VehicleEnergyMetrics(state: GildongiServiceState) {
    val vehicle = state.vehicle
    vehicle.batteryPercent.availableValue()?.let {
        VehicleMetric(
            R.string.vehicle_battery,
            stringResource(R.string.vehicle_percent, it),
            glyph = HomeGlyphType.Battery,
        )
    }
    vehicle.fuelPercent.availableValue()?.let {
        VehicleMetric(R.string.vehicle_fuel, stringResource(R.string.vehicle_percent, it))
    }
    vehicle.rangeMeters.availableValue()?.let {
        VehicleMetric(
            R.string.vehicle_range,
            stringResource(
                R.string.vehicle_kilometers,
                it / 1000f,
            ),
        )
    }
}

@Composable
internal fun VehicleStatusActions(
    state: GildongiServiceState,
    onPermission: () -> Unit,
    onStop: () -> Unit,
) {
    val vehicle = state.vehicle
    // Speed permission is itself needed to confirm PARKED. Use the other platform signals
    // for this recovery action, and hide it if either one is unavailable or restrictive.
    val canRequestPermission = vehicle.gear.availableValue() == VehicleGear.PARK &&
        vehicle.uxRestrictions.availableValue()?.let {
            !it.requiresOptimization && it.activeRestrictions == 0
        } == true &&
        (
            vehicle.speedMetersPerSecond.status == SignalStatus.PERMISSION_REQUIRED ||
                vehicle.rangeMeters.status == SignalStatus.PERMISSION_REQUIRED
            )
    val speechStatus = if (state.presentation == VehiclePresentation.PARKED) {
        when (state.playback.phase) {
            PlaybackPhase.INITIALIZING, PlaybackPhase.SYNTHESIZING -> R.string.voice_preparing
            PlaybackPhase.PLAYING -> R.string.voice_playing
            PlaybackPhase.ERROR -> R.string.voice_error
            else -> null
        }
    } else {
        null
    }
    val canStopSpeech = state.presentation == VehiclePresentation.PARKED && state.playback.isBusy
    if (!canRequestPermission && !canStopSpeech && speechStatus == null) return

    FlowRow(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        if (canRequestPermission) {
            PleosButton(
                text = stringResource(R.string.vehicle_permission),
                onClick = onPermission,
                modifier = Modifier.testTag("vehicle-permission"),
            )
        }
        if (canStopSpeech) {
            PleosButton(
                text = stringResource(R.string.voice_stop),
                onClick = onStop,
                modifier = Modifier.testTag("stop-speech"),
            )
        }
        if (speechStatus != null) {
            Text(
                stringResource(speechStatus),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.testTag("speech-status"),
            )
        }
    }
}

@Composable
private fun VehicleMetric(label: Int, value: String, glyph: HomeGlyphType? = null) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (glyph != null) HomeGlyph(glyph, Modifier.size(28.dp))
        Text(
            stringResource(label),
            style = MaterialTheme.typography.bodyMedium,
            color = PleosTheme.colors.onSurfaceVariant,
        )
        Text(value, style = MaterialTheme.typography.titleMedium)
    }
}

private fun <T> VehicleSignal<T>.availableValue(): T? = value.takeIf {
    status ==
        SignalStatus.AVAILABLE
}
