package dev.klyves.pleos.gildongi.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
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
import dev.klyves.pleos.designsystem.components.actions.PleosButton
import dev.klyves.pleos.designsystem.components.layout.PleosPanel
import dev.klyves.pleos.designsystem.theme.PleosTheme
import dev.klyves.pleos.gildongi.R
import dev.klyves.pleos.gildongi.journey.JourneyEntryPhase
import dev.klyves.pleos.gildongi.journey.JourneyEntryState
import dev.klyves.pleos.gildongi.journey.JourneyPersistence
import java.text.DateFormat
import java.util.Date

@Composable
internal fun JourneyContextPanel(
    modifier: Modifier = Modifier,
    expanded: Boolean,
    entry: JourneyEntryState = JourneyEntryState(),
    interactionAllowed: Boolean = false,
    onRepeatGuidance: () -> Unit = {},
    onEndJourney: () -> Unit = {},
) {
    val colors = PleosTheme.colors
    val confirming = entry.phase == JourneyEntryPhase.CONFIRMING_PREVIOUS
    val active = entry.phase == JourneyEntryPhase.ACTIVE
    val label = stringResource(
        when (entry.phase) {
            JourneyEntryPhase.PREPARING -> R.string.entry_preparing
            JourneyEntryPhase.AWAITING_NEW -> R.string.entry_waiting
            JourneyEntryPhase.CONFIRMING_PREVIOUS -> R.string.entry_confirming
            JourneyEntryPhase.ACTIVE -> R.string.home_current_situation
        },
    )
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
                    entry.active?.situationText
                        ?: entry.record?.takeIf { confirming }?.situationText
                        ?: stringResource(
                            if (entry.phase ==
                                JourneyEntryPhase.PREPARING
                            ) {
                                R.string.entry_preparing
                            } else {
                                R.string.entry_waiting_title
                            },
                        ),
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
                    label,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(
                        horizontal = 18.dp,
                        vertical = 12.dp,
                    ).testTag("entry-phase"),
                )
            }
        }
        if (!active && entry.phase != JourneyEntryPhase.PREPARING) {
            Text(
                stringResource(
                    if (confirming) R.string.entry_previous_prompt else R.string.entry_new_prompt,
                    entry.record?.situationText.orEmpty(),
                ),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.testTag("entry-prompt"),
            )
            if (confirming) {
                val updatedAt = Date(requireNotNull(entry.record).updatedAtMillis)
                val format = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
                Text(
                    stringResource(R.string.entry_last_updated, format.format(updatedAt)),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceTertiary,
                    modifier = Modifier.testTag("entry-last-updated"),
                )
            }
            val voiceHelp = if (confirming) {
                R.string.entry_continue_example
            } else {
                R.string.entry_new_examples
            }
            Text(
                stringResource(voiceHelp),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.testTag("entry-voice-help"),
            )
        }
        val persistenceText = when (entry.persistence) {
            JourneyPersistence.SAVING -> R.string.entry_saving
            JourneyPersistence.FAILED -> R.string.entry_save_failed
            JourneyPersistence.UNCONFIRMED -> R.string.entry_save_unconfirmed
            JourneyPersistence.READ_FAILED -> R.string.entry_read_failed
            else -> null
        }
        if (persistenceText != null) {
            Text(
                stringResource(persistenceText),
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.testTag("entry-persistence"),
            )
        }
        if (interactionAllowed && entry.phase != JourneyEntryPhase.PREPARING) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (!active) {
                    PleosButton(
                        text = stringResource(R.string.entry_repeat),
                        onClick = onRepeatGuidance,
                        modifier = Modifier.testTag("repeat-entry-guidance"),
                    )
                } else {
                    PleosButton(
                        text = stringResource(R.string.entry_end),
                        onClick = onEndJourney,
                        modifier = Modifier.testTag("end-journey"),
                    )
                }
            }
        }
        JourneyNavigationPanel(expanded, interactionAllowed)
    }
}
