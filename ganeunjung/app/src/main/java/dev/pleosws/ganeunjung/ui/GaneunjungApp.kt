package dev.pleosws.ganeunjung.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.a2ui.A2uiSurface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.pleosws.ganeunjung.R
import dev.pleosws.ganeunjung.ui.home.HomeViewModel

@Composable
fun GaneunjungApp(viewModel: HomeViewModel = viewModel()) {
    val surfaces by viewModel.surfaces.collectAsStateWithLifecycle()
    val hasRenderingError by viewModel.hasRenderingError.collectAsStateWithLifecycle()
    val loadingDescription = stringResource(R.string.card_loading)
    val welcomeTitle = stringResource(R.string.journey_ready_title)
    val welcomeBody = stringResource(R.string.journey_ready_body)

    LaunchedEffect(viewModel, welcomeTitle, welcomeBody) {
        viewModel.updateWelcomeText(welcomeTitle, welcomeBody)
    }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(32.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleLarge)
                Text(
                    stringResource(R.string.app_description),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
            ) {
                Column(
                    modifier = Modifier.padding(32.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    when {
                        hasRenderingError -> {
                            Text(
                                welcomeTitle,
                                style = MaterialTheme.typography.headlineSmall,
                            )
                            Text(
                                welcomeBody,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                        surfaces.isEmpty() -> CircularProgressIndicator(
                            modifier = Modifier.semantics { contentDescription = loadingDescription },
                        )
                        else -> surfaces.forEach { surface ->
                            key(surface.id) {
                                A2uiSurface(surfaceModel = surface, modifier = Modifier.testTag("welcome-a2ui"))
                            }
                        }
                    }
                }
            }
        }
    }
}
