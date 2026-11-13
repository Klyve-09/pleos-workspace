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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.klyves.pleos.designsystem.components.actions.PleosButton
import dev.klyves.pleos.designsystem.components.popups.PleosPopup
import dev.klyves.pleos.designsystem.theme.PleosSpacing
import dev.klyves.pleos.designsystem.theme.PleosTextStyles
import dev.klyves.pleos.designsystem.theme.PleosTheme
import dev.klyves.pleos.gildongi.R
import dev.klyves.pleos.gildongi.context.journey.JourneyEntryPhase
import dev.klyves.pleos.gildongi.output.policy.VehiclePresentation

/** Recommendation-first home: taller map (40%), vehicle guidance and Agent results (60%). */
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
) = HomeReadingTheme {
    BoxWithConstraints(
        modifier = modifier.fillMaxSize().background(PleosTheme.colors.background)
            .safeDrawingPadding().padding(PleosSpacing.panel).testTag("home-screen"),
    ) {
        // Keep vehicle-scale text readable: stack the panels rather than shrinking the design.
        val twoPane = maxWidth >= 1_100.dp && maxHeight >= 700.dp && maxWidth > maxHeight
        val compactHeader = maxWidth < 500.dp
        val fontScale = maxOf(1f, LocalDensity.current.fontScale)
        val inlineStatus = !state.preview && maxWidth >= 1_200.dp * fontScale
        // Reserve room for the journey title and More button.
        val statusMaxWidth = maxWidth - 540.dp * fontScale
        val parked = state.services.presentation == VehiclePresentation.PARKED
        Column(verticalArrangement = Arrangement.spacedBy(PleosSpacing.section)) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                HomeHeader(
                    situationText = state.journeyContext?.situationText,
                    compact = compactHeader,
                    preview = state.preview,
                    status = {
                        if (inlineStatus) {
                            VehicleStatusPanel(
                                state.services,
                                Modifier.widthIn(max = statusMaxWidth),
                            )
                        }
                    },
                ) {
                    if (parked) {
                        HomeOptions(
                            state,
                            onAboutClick,
                            onReadVehicle,
                            onRepeatEntryGuidance,
                            onEndJourney,
                        )
                    }
                }
                if (!inlineStatus) {
                    VehicleStatusPanel(state.services, Modifier.fillMaxWidth())
                }
                VehicleStatusActions(state.services, onVehiclePermission, onStopSpeech)
            }
            if (!parked) {
                Text(
                    stringResource(R.string.vehicle_cards_restricted),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.testTag("restricted-home"),
                )
                JourneyContextPanel(
                    Modifier.fillMaxWidth().weight(1f),
                    expanded = true,
                    entry = state.entry,
                    interactionAllowed = false,
                )
                return@Column
            }
            if (twoPane) {
                Row(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    JourneyContextPanel(
                        Modifier.weight(.4f).fillMaxHeight(.8f),
                        expanded = true,
                        entry = state.entry,
                        interactionAllowed = true,
                    )
                    HomeFilmStrip(
                        vertical = true,
                        modifier = Modifier.width(PleosSpacing.section).fillMaxHeight(),
                    )
                    Column(
                        Modifier.weight(.6f).fillMaxHeight().testTag("home-recommendations"),
                        verticalArrangement = Arrangement.spacedBy(PleosSpacing.paragraph),
                    ) {
                        VehicleGuidancePanel(Modifier.weight(.3f), expanded = true)
                        RecommendationPanel(
                            state = state,
                            onNext = onNextRecommendation,
                            onSave = onSaveRecommendation,
                            modifier = Modifier.weight(.7f).fillMaxWidth(),
                            expanded = true,
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier.weight(
                        1f,
                    ).fillMaxWidth().verticalScroll(rememberScrollState()),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(PleosSpacing.paragraph)) {
                        VehicleGuidancePanel(
                            Modifier.fillMaxWidth(),
                            expanded = false,
                        )
                        RecommendationPanel(
                            state,
                            onNextRecommendation,
                            onSaveRecommendation,
                            Modifier.fillMaxWidth(),
                            expanded = false,
                        )
                    }
                    HomeFilmStrip(
                        vertical = false,
                        modifier = Modifier.fillMaxWidth().height(PleosSpacing.section),
                    )
                    JourneyContextPanel(
                        Modifier.fillMaxWidth(),
                        expanded = false,
                        entry = state.entry,
                        interactionAllowed = true,
                        mapAspectRatio = .75f,
                    )
                }
            }
        }
        DemoSpeechCaption(
            text = state.services.speechText,
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }
}

@Composable
private fun HomeReadingTheme(content: @Composable () -> Unit) {
    val base = MaterialTheme.typography
    val typography = remember(base) {
        base.copy(
            headlineMedium = base.headlineMedium.forHome(),
            titleLarge = base.titleLarge.forHome(),
            titleMedium = base.titleMedium.forHome(),
            titleSmall = base.titleSmall.forHome(),
            bodyLarge = base.bodyLarge.forHome(),
            bodyMedium = base.bodyMedium.forHome(),
            bodySmall = base.bodySmall.forHome(),
            labelLarge = base.labelLarge.forHome(),
            labelSmall = base.labelSmall.forHome(),
        )
    }
    MaterialTheme(typography = typography, content = content)
}

private fun TextStyle.forHome() = copy(fontSize = fontSize * 1.16f, lineHeight = lineHeight * 1.16f)

@Composable
private fun HomeHeader(
    situationText: String?,
    compact: Boolean,
    preview: Boolean,
    status: @Composable () -> Unit,
    actions: @Composable () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 80.dp).testTag("home-header"),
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
            situationText ?: stringResource(R.string.app_name),
            style = if (compact) MaterialTheme.typography.titleMedium else PleosTextStyles.heading,
            modifier = Modifier.weight(1f)
                .testTag(if (situationText != null) "journey-title" else "app-title")
                .semantics { heading() },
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
        status()
        actions()
    }
}

@Composable
private fun HomeOptions(
    state: HomeUiState,
    onAboutClick: () -> Unit,
    onReadVehicle: () -> Unit,
    onRepeatEntryGuidance: () -> Unit,
    onEndJourney: () -> Unit,
) {
    // This state leaves the composition whenever parking is no longer confirmed.
    var open by remember(state.entry.revision) { mutableStateOf(false) }
    PleosButton(
        text = stringResource(R.string.home_options),
        onClick = { open = true },
        modifier = Modifier.testTag("home-options"),
    )
    if (!open) return

    PleosPopup(
        title = stringResource(R.string.home_options),
        onDismissRequest = { open = false },
        confirmText = stringResource(R.string.close_notice),
        onConfirm = { open = false },
    ) {
        state.journeyContext?.situationText?.let { situationText ->
            Text(
                text = situationText,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.testTag("journey-situation-details"),
            )
        }
        PleosButton(
            text = stringResource(R.string.vehicle_read),
            onClick = {
                open = false
                onReadVehicle()
            },
            enabled = !state.services.playback.isBusy,
            modifier = Modifier.fillMaxWidth().testTag("read-vehicle"),
        )
        when (state.entry.phase) {
            JourneyEntryPhase.PREPARING -> Unit
            JourneyEntryPhase.ACTIVE -> PleosButton(
                text = stringResource(R.string.entry_end),
                onClick = {
                    open = false
                    onEndJourney()
                },
                modifier = Modifier.fillMaxWidth().testTag("end-journey"),
            )
            else -> PleosButton(
                text = stringResource(R.string.entry_repeat),
                onClick = {
                    open = false
                    onRepeatEntryGuidance()
                },
                enabled = !state.services.playback.isBusy,
                modifier = Modifier.fillMaxWidth().testTag("repeat-entry-guidance"),
            )
        }
        PleosButton(
            text = stringResource(R.string.home_about),
            onClick = {
                open = false
                onAboutClick()
            },
            modifier = Modifier.fillMaxWidth().testTag("about-button"),
        )
    }
}
