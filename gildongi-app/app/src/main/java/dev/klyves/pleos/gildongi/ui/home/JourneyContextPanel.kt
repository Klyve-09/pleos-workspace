package dev.klyves.pleos.gildongi.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.klyves.pleos.designsystem.components.layout.PleosPanel
import dev.klyves.pleos.designsystem.theme.PleosTheme
import dev.klyves.pleos.gildongi.R
import dev.klyves.pleos.gildongi.journey.JourneyContext

@Composable
internal fun JourneyContextPanel(
    modifier: Modifier = Modifier,
    expanded: Boolean,
    journeyContext: JourneyContext? = null,
    interactionAllowed: Boolean = false,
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
        JourneyNavigationPanel(expanded, interactionAllowed)
    }
}
