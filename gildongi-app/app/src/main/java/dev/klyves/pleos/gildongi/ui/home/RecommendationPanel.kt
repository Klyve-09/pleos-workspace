package dev.klyves.pleos.gildongi.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.klyves.pleos.designsystem.components.actions.PleosButton
import dev.klyves.pleos.designsystem.components.actions.PleosButtonStyle
import dev.klyves.pleos.designsystem.theme.PleosTheme
import dev.klyves.pleos.gildongi.R
import dev.klyves.pleos.gildongi.a2ui.renderer.GildongiRecommendationSurface
import dev.klyves.pleos.gildongi.agent.contract.RecommendationContext
import dev.klyves.pleos.gildongi.agent.contract.RecommendationStatus
import dev.klyves.pleos.gildongi.output.recommendation.DestinationConfirmation
import dev.klyves.pleos.gildongi.output.recommendation.RecommendationAction
import dev.klyves.pleos.gildongi.output.recommendation.RecommendationOutput
import dev.klyves.pleos.gildongi.ui.composition.LocalGildongiRecommendations
import dev.klyves.pleos.gildongi.ui.recommendation.GildongiResultCard

@Composable
internal fun RecommendationPanel(
    state: HomeUiState,
    onNext: () -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
    expanded: Boolean,
) {
    val context = state.recommendationContext
    if (context != null) {
        ReceivedRecommendationContext(context, modifier, expanded)
        return
    }
    if (state.preview) {
        GildongiRecommendationSurface(
            card = state.recommendation,
            isSaved = state.isRecommendationSaved,
            index = state.recommendationIndex,
            contextRevision = state.recommendationContext?.contextRevision,
            presentation = state.services.presentation,
            onNext = onNext,
            onSave = onSave,
            modifier = modifier,
            expanded = expanded,
        )
    } else {
        LiveRecommendationPanel(modifier, expanded = expanded) {
            Text(
                stringResource(R.string.recommendation_heading),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                stringResource(R.string.recommendation_waiting),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@Composable
private fun ReceivedRecommendationContext(
    context: RecommendationContext,
    modifier: Modifier,
    expanded: Boolean,
) {
    val recommendations = LocalGildongiRecommendations.current
    val colors = PleosTheme.colors
    LiveRecommendationPanel(modifier, expanded) {
        Text(
            stringResource(R.string.recommendation_heading),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.semantics { heading() },
        )
        if (recommendations == null) {
            Text(
                stringResource(R.string.recommendation_unavailable),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
            )
        } else {
            val result by recommendations.state.collectAsStateWithLifecycle()
            RecommendationChoices(
                result = result,
                onAction = recommendations::act,
                entryRevision = context.contextRevision,
            )
            result.confirmation?.let { target ->
                RecommendedDestinationDialog(
                    target,
                    onDismiss = { recommendations.dismissConfirmation(target.id) },
                    onConfirm = { recommendations.confirmDestination(target.id) },
                )
            }
        }
    }
}

@Composable
private fun LiveRecommendationPanel(
    modifier: Modifier,
    expanded: Boolean,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = PleosTheme.colors
    Surface(
        modifier = modifier.testTag("recommendation-panel"),
        shape = MaterialTheme.shapes.large,
        color = colors.surface,
        border = BorderStroke(1.dp, colors.border),
        shadowElevation = 3.dp,
    ) {
        Column(
            modifier = Modifier
                .then(if (expanded) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                .padding(28.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
            content = content,
        )
    }
}

@Composable
private fun RecommendedDestinationDialog(
    target: DestinationConfirmation,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    AlertDialog(
        modifier = Modifier.testTag("recommended-destination-dialog"),
        onDismissRequest = onDismiss,
        title = {
            Text(stringResource(R.string.recommendation_confirm_destination))
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(target.destination.name, Modifier.testTag("recommended-destination-name"))
                if (target.address.isNotBlank()) Text(target.address)
                target.previousDestination?.let {
                    Text(stringResource(R.string.recommendation_replace_destination, it.name))
                }
            }
        },
        confirmButton = {
            PleosButton(
                text = stringResource(R.string.navigation_start),
                onClick = onConfirm,
                modifier = Modifier.testTag("confirm-recommended-destination"),
                style = PleosButtonStyle.Filled,
            )
        },
        dismissButton = {
            PleosButton(
                text = stringResource(R.string.navigation_cancel),
                onClick = onDismiss,
                modifier = Modifier.testTag("cancel-recommended-destination"),
            )
        },
    )
}

@Composable
private fun RecommendationChoices(
    result: RecommendationOutput,
    onAction: (RecommendationAction, Long, Long) -> Unit,
    entryRevision: Long,
) {
    val current = result.current?.takeIf { it.session.revision == entryRevision }
    if (current != null) {
        key(current.id) { GildongiResultCard(current, result, onAction) }
    } else if (result.status == RecommendationStatus.IDLE) {
        Text(
            stringResource(R.string.recommendation_voice_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = PleosTheme.colors.onSurfaceVariant,
        )
    }
    val status = when (result.status) {
        RecommendationStatus.IDLE, RecommendationStatus.SELECTED -> null
        RecommendationStatus.SEARCHING -> R.string.recommendation_searching
        RecommendationStatus.NEEDS_LOCATION -> R.string.recommendation_needs_location
        RecommendationStatus.NEEDS_ROUTE -> R.string.recommendation_needs_route
        RecommendationStatus.NEEDS_MAP -> R.string.recommendation_needs_map
        RecommendationStatus.NEEDS_KEY -> R.string.recommendation_needs_key
        RecommendationStatus.NO_PLACE -> R.string.recommendation_no_place
        RecommendationStatus.DEFERRED -> R.string.recommendation_deferred
        RecommendationStatus.UNAVAILABLE -> R.string.recommendation_unavailable
        RecommendationStatus.EXPIRED -> R.string.recommendation_expired
    }
    status?.let {
        Text(
            stringResource(it),
            modifier = Modifier.testTag("recommendation-status"),
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}
