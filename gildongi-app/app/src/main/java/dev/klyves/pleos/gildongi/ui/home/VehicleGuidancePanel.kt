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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.klyves.pleos.designsystem.components.actions.PleosButton
import dev.klyves.pleos.designsystem.components.actions.PleosControlSize
import dev.klyves.pleos.designsystem.theme.PleosSpacing
import dev.klyves.pleos.designsystem.theme.PleosTheme
import dev.klyves.pleos.gildongi.R
import dev.klyves.pleos.gildongi.agent.contract.PlaceRequest
import dev.klyves.pleos.gildongi.output.presentation.body
import dev.klyves.pleos.gildongi.output.presentation.title
import dev.klyves.pleos.gildongi.output.recommendation.VehicleAdviceOutput
import dev.klyves.pleos.gildongi.output.recommendation.VehicleAdvicePhase
import dev.klyves.pleos.gildongi.ui.composition.LocalGildongiVehicleRecommendations

/** Renders the vehicle Agent's contextual action, never interprets sensor values itself. */
@Composable
internal fun VehicleGuidancePanel(modifier: Modifier = Modifier, expanded: Boolean) {
    val colors = PleosTheme.colors
    val owner = LocalGildongiVehicleRecommendations.current
    val output = owner?.state?.collectAsStateWithLifecycle()?.value ?: VehicleAdviceOutput()
    val proposal = output.proposal
    Surface(
        modifier.fillMaxWidth().testTag("vehicle-guidance-panel"),
        color = colors.surfaceVariant,
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, colors.border),
    ) {
        Column(
            Modifier.padding(PleosSpacing.paragraph),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(PleosSpacing.paragraph),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    stringResource(proposal?.kind?.title ?: R.string.vehicle_agent_title),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.semantics { heading() }.testTag(
                        if (proposal == null) "vehicle-agent-heading" else "vehicle-agent-action",
                    ),
                )
                PleosButton(
                    text = stringResource(
                        if (output.phase ==
                            VehicleAdvicePhase.IDLE
                        ) {
                            R.string.vehicle_agent_request
                        } else {
                            R.string.vehicle_agent_refresh
                        },
                    ),
                    onClick = { owner?.request() },
                    size = PleosControlSize.Small,
                    enabled = owner != null,
                    modifier = Modifier.testTag("vehicle-agent-request"),
                )
            }
            if (proposal != null) {
                Column(
                    Modifier.then(
                        if (expanded) {
                            Modifier.weight(1f).verticalScroll(rememberScrollState())
                        } else {
                            Modifier
                        },
                    ),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        stringResource(proposal.kind.body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.testTag("vehicle-guidance-message"),
                    )
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val lookupLabel = when (proposal.kind.lookup) {
                        PlaceRequest.CAFE -> R.string.vehicle_agent_find_cafe
                        PlaceRequest.LODGING -> R.string.vehicle_agent_find_lodging
                        PlaceRequest.PARKING -> R.string.vehicle_agent_find_parking
                        else -> null
                    }
                    if (lookupLabel != null) {
                        PleosButton(
                            text = stringResource(lookupLabel),
                            onClick = { owner?.findPlace() },
                            size = PleosControlSize.Small,
                            modifier = Modifier.testTag("vehicle-agent-find-place"),
                        )
                    }
                    PleosButton(
                        text = stringResource(R.string.vehicle_agent_read),
                        onClick = { owner?.read() },
                        size = PleosControlSize.Small,
                        enabled = output.canRead,
                        modifier = Modifier.testTag("vehicle-agent-read"),
                    )
                    val count = output.result?.proposals?.size ?: 0
                    if (count > 1) {
                        PleosButton(
                            text = stringResource(
                                R.string.vehicle_agent_next,
                                output.index + 1,
                                count,
                            ),
                            onClick = { owner?.next() },
                            size = PleosControlSize.Small,
                            modifier = Modifier.testTag("vehicle-agent-next"),
                        )
                    }
                }
            } else {
                Text(
                    stringResource(
                        when (output.phase) {
                            VehicleAdvicePhase.NEEDS_CONTEXT -> R.string.vehicle_agent_context
                            VehicleAdvicePhase.UNAVAILABLE -> R.string.vehicle_agent_unavailable
                            VehicleAdvicePhase.NO_PROPOSAL -> R.string.vehicle_agent_no_proposal
                            VehicleAdvicePhase.CHANGED -> R.string.vehicle_agent_changed
                            else -> R.string.vehicle_agent_intro
                        },
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.testTag("vehicle-guidance-message"),
                )
            }
        }
    }
}
