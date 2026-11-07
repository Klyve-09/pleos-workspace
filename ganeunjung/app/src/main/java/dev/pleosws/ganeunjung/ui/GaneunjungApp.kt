package dev.pleosws.ganeunjung.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.pleosws.designsystem.theme.PleosSpacing
import dev.pleosws.designsystem.theme.PleosTextStyles
import dev.pleosws.ganeunjung.R
import dev.pleosws.ganeunjung.ui.home.HomeBackground
import dev.pleosws.ganeunjung.ui.home.HomeViewModel
import dev.pleosws.ganeunjung.ui.notices.OpenSourceNoticesEntry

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
        Box(modifier = Modifier.fillMaxSize()) {
            HomeBackground()
            Column(
                modifier = Modifier
                    .safeDrawingPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(PleosSpacing.panel),
                verticalArrangement = Arrangement.spacedBy(PleosSpacing.section),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(PleosSpacing.heading)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(PleosSpacing.heading),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Image(
                            painter = painterResource(R.drawable.ic_launcher),
                            contentDescription = null,
                            modifier = Modifier
                                .size(56.dp)
                                .clip(MaterialTheme.shapes.small),
                        )
                        Text(stringResource(R.string.app_name), style = PleosTextStyles.heading)
                    }
                    Text(
                        stringResource(R.string.app_description),
                        style = PleosTextStyles.supporting,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                ) {
                    Column(
                        modifier = Modifier.padding(PleosSpacing.panel),
                        verticalArrangement = Arrangement.spacedBy(PleosSpacing.paragraph),
                    ) {
                        when {
                            hasRenderingError -> {
                                Text(
                                    welcomeTitle,
                                    style = PleosTextStyles.section,
                                )
                                Text(
                                    welcomeBody,
                                    style = PleosTextStyles.body,
                                )
                            }
                            surfaces.isEmpty() -> CircularProgressIndicator(
                                modifier = Modifier.semantics {
                                    contentDescription =
                                        loadingDescription
                                },
                            )
                            else -> surfaces.forEach { surface ->
                                key(surface.id) {
                                    A2uiSurface(
                                        surfaceModel = surface,
                                        modifier = Modifier.testTag("welcome-a2ui"),
                                    )
                                }
                            }
                        }
                    }
                }
                OpenSourceNoticesEntry()
            }
        }
    }
}
