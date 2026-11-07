package dev.klyves.pleos.gildongi.ui.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.klyves.pleos.gildongi.data.pleos.GildongiServiceState
import dev.klyves.pleos.gildongi.journey.JourneyContext

@Composable
fun HomeRoute(
    onAboutClick: () -> Unit,
    journeyContext: JourneyContext? = null,
    viewModel: HomeViewModel = viewModel(),
    services: GildongiServiceState = GildongiServiceState(),
    onVehiclePermission: () -> Unit = {},
    onReadVehicle: () -> Unit = {},
    onStopSpeech: () -> Unit = {},
    onVoiceCommand: () -> Unit = {},
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(journeyContext?.revision) {
        viewModel.onJourneyContext(journeyContext?.revision ?: 0L)
    }
    LaunchedEffect(services.commandEvent?.id) {
        services.commandEvent?.let(viewModel::applyVoiceCommand)
    }
    HomeScreen(
        state = state.copy(journeyContext = journeyContext, services = services),
        onAboutClick = onAboutClick,
        onVehiclePermission = onVehiclePermission,
        onReadVehicle = onReadVehicle,
        onStopSpeech = onStopSpeech,
        onVoiceCommand = onVoiceCommand,
        onNextRecommendation = viewModel::nextRecommendation,
        onSaveRecommendation = viewModel::toggleSavedRecommendation,
    )
}
