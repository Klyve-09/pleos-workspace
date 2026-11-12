package dev.klyves.pleos.gildongi.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.klyves.pleos.designsystem.components.actions.PleosButton
import dev.klyves.pleos.designsystem.components.actions.PleosButtonStyle
import dev.klyves.pleos.designsystem.components.actions.PleosControlSize
import dev.klyves.pleos.designsystem.components.popups.PleosPopup
import dev.klyves.pleos.designsystem.theme.PleosTheme
import dev.klyves.pleos.gildongi.R
import dev.klyves.pleos.gildongi.a2ui.renderer.GildongiRecommendationSurface
import dev.klyves.pleos.gildongi.agent.contract.PlaceRequest
import dev.klyves.pleos.gildongi.agent.contract.RecommendationContext
import dev.klyves.pleos.gildongi.agent.contract.RecommendationStatus
import dev.klyves.pleos.gildongi.output.presentation.label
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
        LiveRecommendationPanel(modifier, expanded = false) {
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
                onSearch = { recommendations.search(it, context.contextRevision) },
                onAction = recommendations::act,
                onSummary = { recommendations.showSummary(context.contextRevision) },
                onChecklist = { recommendations.showChecklist(context.contextRevision) },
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
                .background(
                    Brush.verticalGradient(
                        listOf(
                            lerp(colors.surface, colors.informativeActive, .09f),
                            colors.surface,
                        ),
                    ),
                )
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
    onSearch: (PlaceRequest) -> Unit,
    onAction: (RecommendationAction, Long, Long) -> Unit,
    onSummary: () -> Unit,
    onChecklist: () -> Unit,
    entryRevision: Long,
) {
    val searching = result.status == RecommendationStatus.SEARCHING
    var showOptions by remember(entryRevision, searching) { mutableStateOf(false) }
    val current = result.current?.takeIf { it.session.revision == entryRevision }
    if (current != null) {
        key(current.id) { GildongiResultCard(current, result, onAction) }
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
    PleosButton(
        text = stringResource(PlaceRequest.CONTEXTUAL.label),
        onClick = { onSearch(PlaceRequest.CONTEXTUAL) },
        loading = searching,
        loadingDescription = stringResource(R.string.recommendation_searching),
        modifier = Modifier.fillMaxWidth().testTag("recommendation-search-CONTEXTUAL"),
        style = PleosButtonStyle.Filled,
        size = PleosControlSize.Large,
    )
    PleosButton(
        text = stringResource(R.string.recommendation_options),
        onClick = { showOptions = true },
        enabled = !searching,
        modifier = Modifier.testTag("recommendation-options"),
    )
    if (showOptions) {
        RecommendationOptions(
            result = result,
            onDismiss = { showOptions = false },
            onSearch = onSearch,
            onSummary = onSummary,
            onChecklist = onChecklist,
        )
    }
}

@Composable
private fun RecommendationOptions(
    result: RecommendationOutput,
    onDismiss: () -> Unit,
    onSearch: (PlaceRequest) -> Unit,
    onSummary: () -> Unit,
    onChecklist: () -> Unit,
) {
    PleosPopup(
        title = stringResource(R.string.recommendation_options),
        onDismissRequest = onDismiss,
        confirmText = stringResource(R.string.close_notice),
        onConfirm = onDismiss,
        modifier = Modifier.testTag("recommendation-options-dialog"),
    ) {
        for (commute in listOf(false, true)) {
            Text(
                stringResource(
                    if (commute) {
                        R.string.recommendation_commute
                    } else {
                        R.string.recommendation_travel
                    },
                ),
                style = MaterialTheme.typography.titleSmall,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                PlaceRequest.entries.filter {
                    it != PlaceRequest.CONTEXTUAL && it.commute == commute
                }.forEach { kind ->
                    PleosButton(
                        text = stringResource(kind.label),
                        onClick = {
                            onDismiss()
                            onSearch(kind)
                        },
                        modifier = Modifier.testTag("recommendation-search-${kind.name}"),
                    )
                }
            }
        }
        if (result.hasSummary) {
            PleosButton(
                text = stringResource(R.string.recommendation_summary),
                onClick = {
                    onDismiss()
                    onSummary()
                },
                modifier = Modifier.testTag("recommendation-show-summary"),
            )
        }
        if (result.hasChecklist) {
            PleosButton(
                text = stringResource(R.string.recommendation_checklist),
                onClick = {
                    onDismiss()
                    onChecklist()
                },
                modifier = Modifier.testTag("recommendation-show-checklist"),
            )
        }
    }
}
