package dev.klyves.pleos.gildongi.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.klyves.pleos.designsystem.components.layout.PleosPanel
import dev.klyves.pleos.designsystem.theme.PleosSpacing
import dev.klyves.pleos.designsystem.theme.PleosTheme
import dev.klyves.pleos.gildongi.R
import dev.klyves.pleos.gildongi.journey.JourneyContext

@Composable
internal fun JourneyContextPanel(
    modifier: Modifier = Modifier,
    expanded: Boolean,
    journeyContext: JourneyContext? = null,
) {
    val colors = PleosTheme.colors
    PleosPanel(modifier.testTag("journey-context-panel")) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    stringResource(R.string.home_journey_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.onSurfaceTertiary,
                )
                Text(
                    journeyContext?.situationText ?: stringResource(R.string.home_journey_title),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.testTag("journey-title"),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Surface(
                color = colors.informativeActive.copy(alpha = .12f),
                shape = MaterialTheme.shapes.small,
            ) {
                Text(
                    stringResource(
                        if (journeyContext ==
                            null
                        ) {
                            R.string.home_travel_situation
                        } else {
                            R.string.home_current_situation
                        },
                    ),
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                )
            }
        }
        if (journeyContext != null) {
            Text(
                stringResource(R.string.home_journey_context_note),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
            return@PleosPanel
        }
        JourneyMapPreview(
            modifier = if (expanded) {
                Modifier.weight(1f).fillMaxWidth()
            } else {
                Modifier.fillMaxWidth().height(380.dp)
            },
        )
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    stringResource(R.string.home_destination_label),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceTertiary,
                )
                Text(
                    stringResource(R.string.home_destination),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            Surface(color = colors.surfaceLow, shape = MaterialTheme.shapes.small) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        Modifier
                            .size(10.dp)
                            .clip(MaterialTheme.shapes.small)
                            .background(colors.informativeActive),
                    )
                    Text(
                        stringResource(R.string.home_departure_scene),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
        HorizontalDivider(color = colors.border)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(PleosSpacing.heading),
        ) {
            JourneyMetric(
                stringResource(R.string.home_arrival_label),
                stringResource(R.string.home_arrival_value),
                Modifier.weight(1f),
            )
            JourneyMetric(
                stringResource(R.string.home_remaining_distance_label),
                stringResource(R.string.home_remaining_distance_value),
                Modifier.weight(1f),
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.medium)
                .background(colors.surfaceLow)
                .padding(20.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            HomeGlyph(HomeGlyphType.Battery, Modifier.size(36.dp), color = colors.informativeActive)
            JourneyMetric(
                stringResource(R.string.home_charge_label),
                stringResource(R.string.home_charge_value),
                Modifier.weight(1f),
                small = true,
            )
            JourneyMetric(
                stringResource(R.string.home_range_label),
                stringResource(R.string.home_range_value),
                Modifier.weight(1.4f),
                small = true,
            )
        }
    }
}

@Composable
private fun JourneyMetric(
    label: String,
    value: String,
    modifier: Modifier,
    small: Boolean = false,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = PleosTheme.colors.onSurfaceTertiary,
        )
        Text(
            value,
            style = if (small) {
                MaterialTheme.typography.titleSmall
            } else {
                MaterialTheme.typography.titleLarge
            },
        )
    }
}
