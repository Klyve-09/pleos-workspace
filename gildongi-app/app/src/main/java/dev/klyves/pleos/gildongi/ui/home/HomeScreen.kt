package dev.klyves.pleos.gildongi.ui.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.klyves.pleos.designsystem.components.actions.PleosControlSize
import dev.klyves.pleos.designsystem.components.actions.PleosIconButton
import dev.klyves.pleos.designsystem.theme.PleosSpacing
import dev.klyves.pleos.designsystem.theme.PleosTextStyles
import dev.klyves.pleos.designsystem.theme.PleosTheme
import dev.klyves.pleos.gildongi.R

/** Figma's two-pane composition, with independently replaceable journey and recommendation UI. */
@Composable
fun HomeScreen(
    state: HomeUiState,
    onAboutClick: () -> Unit,
    onNextRecommendation: () -> Unit,
    onSaveRecommendation: () -> Unit,
    modifier: Modifier = Modifier,
    onRepeatEntryGuidance: () -> Unit = {},
    onEndJourney: () -> Unit = {},
    onVehiclePermission: () -> Unit = {},
    onReadVehicle: () -> Unit = {},
    onStopSpeech: () -> Unit = {},
) {
    BoxWithConstraints(
        modifier = modifier.fillMaxSize().background(PleosTheme.colors.background)
            .safeDrawingPadding().padding(PleosSpacing.panel).testTag("home-screen"),
    ) {
        // Keep vehicle-scale text readable: stack the panels rather than shrinking the design.
        val twoPane = maxWidth >= 1_100.dp && maxHeight >= 700.dp && maxWidth > maxHeight
        val compactHeader = maxWidth < 500.dp
        Column(verticalArrangement = Arrangement.spacedBy(PleosSpacing.section)) {
            HomeHeader(
                onAboutClick,
                compact = compactHeader,
                preview = state.preview,
            )
            VehicleStatusPanel(
                state.services,
                onVehiclePermission,
                onReadVehicle,
                onStopSpeech,
            )
            if (state.services.presentation !=
                dev.klyves.pleos.gildongi.vehicle.VehiclePresentation.PARKED
            ) {
                Text(
                    stringResource(R.string.vehicle_cards_restricted),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.testTag("restricted-home"),
                )
                JourneyContextPanel(
                    Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()),
                    expanded = false,
                    entry = state.entry,
                    onRepeatGuidance = onRepeatEntryGuidance,
                    onEndJourney = onEndJourney,
                    interactionAllowed = false,
                )
                return@Column
            }
            if (twoPane) {
                Row(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(PleosSpacing.section),
                ) {
                    JourneyContextPanel(
                        Modifier.weight(.59f).fillMaxHeight(),
                        expanded = true,
                        entry = state.entry,
                        onRepeatGuidance = onRepeatEntryGuidance,
                        onEndJourney = onEndJourney,
                        interactionAllowed = true,
                    )
                    RecommendationPanel(
                        state = state,
                        onNext = onNextRecommendation,
                        onSave = onSaveRecommendation,
                        modifier = Modifier.weight(.41f).fillMaxHeight(),
                        expanded = true,
                    )
                }
            } else {
                Column(
                    modifier = Modifier.weight(
                        1f,
                    ).fillMaxWidth().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(PleosSpacing.section),
                ) {
                    JourneyContextPanel(
                        Modifier.fillMaxWidth(),
                        expanded = false,
                        entry = state.entry,
                        onRepeatGuidance = onRepeatEntryGuidance,
                        onEndJourney = onEndJourney,
                        interactionAllowed = true,
                    )
                    RecommendationPanel(
                        state,
                        onNextRecommendation,
                        onSaveRecommendation,
                        Modifier.fillMaxWidth(),
                        expanded = false,
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeHeader(onAboutClick: () -> Unit, compact: Boolean, preview: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 80.dp),
        horizontalArrangement = Arrangement.spacedBy(if (compact) 8.dp else PleosSpacing.heading),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(
            painter = painterResource(R.drawable.ic_launcher),
            contentDescription = null,
            modifier = Modifier.size(
                if (compact) 40.dp else 56.dp,
            ).clip(MaterialTheme.shapes.small),
        )
        Text(
            stringResource(R.string.app_name),
            style = if (compact) MaterialTheme.typography.titleMedium else PleosTextStyles.heading,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (!compact && preview) {
            Surface(color = PleosTheme.colors.surfaceVariant, shape = MaterialTheme.shapes.small) {
                Text(
                    text = stringResource(R.string.home_preview),
                    style = MaterialTheme.typography.labelSmall,
                    color = PleosTheme.colors.onSurfaceTertiary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                )
            }
        }
        PleosIconButton(
            contentDescription = stringResource(R.string.home_about),
            onClick = onAboutClick,
            modifier = Modifier.testTag("about-button"),
            size = if (compact) PleosControlSize.Small else PleosControlSize.Medium,
        ) {
            Icon(
                painterResource(R.drawable.ic_home_about),
                contentDescription = null,
                modifier = Modifier.size(48.dp),
            )
        }
    }
}
