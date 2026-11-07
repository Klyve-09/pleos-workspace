package dev.pleosws.ganeunjung.ui.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel

@Composable
fun HomeRoute(onAboutClick: () -> Unit, viewModel: HomeViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    HomeScreen(
        state = state,
        onAboutClick = onAboutClick,
        onNextRecommendation = viewModel::nextRecommendation,
        onSaveRecommendation = viewModel::toggleSavedRecommendation,
    )
}
