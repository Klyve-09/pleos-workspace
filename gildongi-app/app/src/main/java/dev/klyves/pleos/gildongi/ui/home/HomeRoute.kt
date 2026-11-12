package dev.klyves.pleos.gildongi.ui.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.klyves.pleos.gildongi.context.journey.JourneyEntryState
import dev.klyves.pleos.gildongi.output.status.GildongiServiceState

@Composable
fun HomeRoute(
    onAboutClick: () -> Unit,
    entry: JourneyEntryState = JourneyEntryState(),
    onRepeatEntryGuidance: () -> Unit = {},
    onEndJourney: () -> Unit = {},
    viewModel: HomeViewModel = viewModel(),
    services: GildongiServiceState = GildongiServiceState(),
    onVehiclePermission: () -> Unit = {},
    onReadVehicle: () -> Unit = {},
    onStopSpeech: () -> Unit = {},
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    HomeScreen(
        state = state.copy(entry = entry, services = services),
        onRepeatEntryGuidance = onRepeatEntryGuidance,
        onEndJourney = onEndJourney,
        onAboutClick = onAboutClick,
        onVehiclePermission = onVehiclePermission,
        onReadVehicle = onReadVehicle,
        onStopSpeech = onStopSpeech,
        onNextRecommendation = viewModel::nextRecommendation,
        onSaveRecommendation = viewModel::toggleSavedRecommendation,
    )
}
