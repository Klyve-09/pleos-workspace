package dev.klyves.pleos.gildongi.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.klyves.pleos.designsystem.components.actions.PleosButton
import dev.klyves.pleos.designsystem.components.actions.PleosButtonStyle
import dev.klyves.pleos.designsystem.components.actions.PleosControlSize
import dev.klyves.pleos.designsystem.components.popups.PleosPopup
import dev.klyves.pleos.designsystem.theme.PleosTheme
import dev.klyves.pleos.gildongi.R
import dev.klyves.pleos.gildongi.recommendation.DestinationConfirmation
import dev.klyves.pleos.gildongi.recommendation.LocalGildongiRecommendations
import dev.klyves.pleos.gildongi.recommendation.PlaceRequest
import dev.klyves.pleos.gildongi.recommendation.RecommendationAction
import dev.klyves.pleos.gildongi.recommendation.RecommendationContext
import dev.klyves.pleos.gildongi.recommendation.RecommendationOutput
import dev.klyves.pleos.gildongi.recommendation.RecommendationStatus
import dev.klyves.pleos.gildongi.ui.cards.GildongiRecommendationSurface
import dev.klyves.pleos.gildongi.ui.cards.GildongiResultSurface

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
        GildongiRecommendationSurface(state, onNext, onSave, modifier, expanded)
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

/** Native presentation owned by the app; its data and actions come through the A2UI component. */
@Composable
internal fun RecommendationPreview(
    cardId: String,
    title: String,
    body: String,
    category: String,
    isSaved: Boolean,
    recommendationIndex: Int,
    onNext: () -> Unit,
    onSave: () -> Unit,
    modifier: Modifier,
    expanded: Boolean,
) {
    val colors = PleosTheme.colors
    val cardScroll = key(cardId) { rememberScrollState() }
    Column(
        modifier = modifier.testTag("recommendation-panel"),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                stringResource(R.string.home_recommendations_label),
                style = MaterialTheme.typography.labelLarge,
                color = colors.onSurfaceTertiary,
            )
            Text(
                stringResource(R.string.home_recommendations_title),
                style = MaterialTheme.typography.titleMedium,
            )
        }
        Surface(
            modifier = if (expanded) {
                Modifier.weight(1f).fillMaxWidth()
            } else {
                Modifier.fillMaxWidth()
            },
            shape = MaterialTheme.shapes.large,
            color = colors.surface,
            border = BorderStroke(1.dp, colors.border),
            shadowElevation = 3.dp,
        ) {
            Column(
                modifier = Modifier.testTag("recommendation-card").then(
                    if (expanded) Modifier.verticalScroll(cardScroll) else Modifier,
                ),
            ) {
                Box {
                    Image(
                        painter = painterResource(R.drawable.home_recommendation_coast),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxWidth().aspectRatio(1.45f),
                    )
                    Surface(
                        modifier = Modifier.align(Alignment.TopStart).padding(24.dp),
                        color = Color.White.copy(alpha = .95f),
                        contentColor = Color(0xFF131417),
                        shape = MaterialTheme.shapes.small,
                    ) {
                        Text(
                            category,
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        )
                    }
                }
                Column(
                    modifier = Modifier.padding(28.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        HomeGlyph(
                            HomeGlyphType.Location,
                            Modifier.size(28.dp),
                            colors.onSurfaceTertiary,
                        )
                        Text(
                            stringResource(R.string.home_card_location),
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceTertiary,
                        )
                    }
                    Text(
                        title,
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Text(
                        body,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            PleosButton(
                text = stringResource(
                    if (isSaved) R.string.home_saved else R.string.home_save,
                ),
                onClick = onSave,
                modifier = Modifier
                    .weight(1f)
                    .testTag("save-recommendation")
                    .semantics { selected = isSaved },
                style = if (isSaved) {
                    PleosButtonStyle.Filled
                } else {
                    PleosButtonStyle.Basic
                },
                leadingIcon = { HomeGlyph(HomeGlyphType.Bookmark, Modifier.size(28.dp)) },
            )
            PleosButton(
                text = stringResource(R.string.home_next),
                onClick = onNext,
                modifier = Modifier.weight(1.2f).testTag("next-recommendation"),
                style = PleosButtonStyle.Filled,
                trailingIcon = { HomeGlyph(HomeGlyphType.Next, Modifier.size(28.dp)) },
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            repeat(HomePreviewCards.size) { index ->
                Box(
                    Modifier
                        .padding(horizontal = 5.dp)
                        .size(if (index == recommendationIndex) 10.dp else 8.dp)
                        .clip(MaterialTheme.shapes.small)
                        .background(
                            if (index ==
                                recommendationIndex
                            ) {
                                colors.primary
                            } else {
                                colors.border
                            },
                        ),
                )
            }
            Text(
                stringResource(
                    R.string.home_card_position,
                    recommendationIndex + 1,
                    HomePreviewCards.size,
                ),
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceTertiary,
                modifier = Modifier.padding(start = 14.dp),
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
        key(current.id) { GildongiResultSurface(current, result, onAction) }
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
