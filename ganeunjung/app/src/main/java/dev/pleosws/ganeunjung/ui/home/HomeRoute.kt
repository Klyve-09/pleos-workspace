package dev.pleosws.ganeunjung.ui.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.pleosws.ganeunjung.journey.JourneyContext

@Composable
fun HomeRoute(
    onAboutClick: () -> Unit,
    journeyContext: JourneyContext? = null,
    viewModel: HomeViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    HomeScreen(
        state = state.copy(journeyContext = journeyContext),
        onAboutClick = onAboutClick,
        onNextRecommendation = viewModel::nextRecommendation,
        onSaveRecommendation = viewModel::toggleSavedRecommendation,
    )
}
