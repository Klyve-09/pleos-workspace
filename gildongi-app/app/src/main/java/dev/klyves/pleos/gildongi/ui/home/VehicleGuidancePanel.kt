package dev.klyves.pleos.gildongi.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.klyves.pleos.designsystem.theme.PleosSpacing
import dev.klyves.pleos.designsystem.theme.PleosTheme
import dev.klyves.pleos.gildongi.R
import dev.klyves.pleos.gildongi.output.status.GildongiServiceState
import dev.klyves.pleos.vehicle.SignalStatus

/** Short vehicle guidance, independent of the Agent's place-card and request lifetimes. */
@Composable
internal fun VehicleGuidancePanel(
    state: GildongiServiceState,
    modifier: Modifier = Modifier,
    expanded: Boolean,
) {
    val colors = PleosTheme.colors
    val hasEnergy = with(state.vehicle) {
        listOf(batteryPercent, fuelPercent, rangeMeters).any {
            it.status == SignalStatus.AVAILABLE && it.value != null
        }
    }
    Surface(
        modifier.fillMaxWidth().testTag("vehicle-guidance-panel"),
        color = colors.surfaceVariant,
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, colors.border),
    ) {
        Column(
            Modifier.then(
                if (expanded) Modifier.verticalScroll(rememberScrollState()) else Modifier,
            )
                .padding(PleosSpacing.paragraph),
            verticalArrangement = Arrangement.spacedBy(PleosSpacing.heading),
        ) {
            Text(
                stringResource(R.string.home_vehicle_guidance),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() },
            )
            if (hasEnergy) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(PleosSpacing.panel),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    VehicleEnergyMetrics(state)
                }
            }
            Text(
                stringResource(
                    if (hasEnergy) R.string.home_vehicle_check else R.string.home_vehicle_waiting,
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
                modifier = Modifier.testTag("vehicle-guidance-message"),
            )
        }
    }
}
