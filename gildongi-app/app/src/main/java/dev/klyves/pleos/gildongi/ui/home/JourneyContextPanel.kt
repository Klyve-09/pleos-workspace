package dev.klyves.pleos.gildongi.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.klyves.pleos.designsystem.components.layout.PleosPanel
import dev.klyves.pleos.designsystem.theme.PleosTheme
import dev.klyves.pleos.gildongi.R
import dev.klyves.pleos.gildongi.agent.contract.RecommendationStatus
import dev.klyves.pleos.gildongi.context.journey.JourneyEntryPhase
import dev.klyves.pleos.gildongi.context.journey.JourneyEntryState
import dev.klyves.pleos.gildongi.context.journey.JourneyPersistence
import dev.klyves.pleos.gildongi.ui.composition.LocalGildongiRecommendations

@Composable
internal fun JourneyContextPanel(
    modifier: Modifier = Modifier,
    expanded: Boolean,
    entry: JourneyEntryState = JourneyEntryState(),
    interactionAllowed: Boolean = false,
    mapAspectRatio: Float? = null,
) {
    val active = entry.phase == JourneyEntryPhase.ACTIVE
    val recommendations = LocalGildongiRecommendations.current
    val showVoiceHint = if (interactionAllowed && active && recommendations != null) {
        val result = recommendations.state.collectAsStateWithLifecycle().value
        result.status != RecommendationStatus.SEARCHING &&
            result.current?.session?.revision != entry.revision
    } else {
        false
    }
    val warning = if (interactionAllowed) {
        when (entry.persistence) {
            JourneyPersistence.FAILED -> R.string.entry_save_failed
            JourneyPersistence.UNCONFIRMED -> R.string.entry_save_unconfirmed
            JourneyPersistence.READ_FAILED -> R.string.entry_read_failed
            else -> null
        }
    } else {
        null
    }
    PleosPanel(modifier.testTag("journey-context-panel")) {
        JourneyNavigationPanel(
            expanded = expanded,
            interactionAllowed = interactionAllowed,
            journeyDetails = if (interactionAllowed && (!active || showVoiceHint)) {
                { JourneyEntryDetails(entry) }
            } else {
                null
            },
            journeyWarning = warning,
            mapAspectRatio = mapAspectRatio,
        )
    }
}

@Composable
private fun JourneyEntryDetails(entry: JourneyEntryState) {
    val phase = entry.phase
    if (phase == JourneyEntryPhase.ACTIVE) {
        Text(
            stringResource(R.string.recommendation_voice_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = PleosTheme.colors.onSurfaceVariant,
        )
        return
    }
    val confirming = phase == JourneyEntryPhase.CONFIRMING_PREVIOUS
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            stringResource(
                when (phase) {
                    JourneyEntryPhase.PREPARING -> R.string.entry_preparing
                    JourneyEntryPhase.CONFIRMING_PREVIOUS -> R.string.entry_confirming
                    else -> R.string.entry_waiting
                },
            ),
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.testTag("entry-phase"),
        )
        Text(
            entry.record?.takeIf { confirming }?.situationText
                ?: stringResource(R.string.entry_waiting_title),
            style = MaterialTheme.typography.headlineMedium.copy(
                fontSize = 56.sp,
                lineHeight = 64.sp,
            ),
            modifier = Modifier.testTag("journey-title"),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (phase != JourneyEntryPhase.PREPARING) {
            Text(
                stringResource(
                    if (confirming) {
                        R.string.entry_continue_example
                    } else {
                        R.string.entry_new_examples
                    },
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = PleosTheme.colors.onSurfaceVariant,
                modifier = Modifier.testTag("entry-voice-help"),
            )
        }
    }
}
