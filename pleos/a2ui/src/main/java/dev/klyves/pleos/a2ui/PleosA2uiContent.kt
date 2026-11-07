package dev.klyves.pleos.a2ui

import androidx.a2ui.compose.ui.A2uiCatalog
import androidx.a2ui.model.protocol.A2uiClientEventMessage
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.material3.a2ui.A2uiSurface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import dev.klyves.pleos.designsystem.theme.PleosTextStyles

@Composable
fun rememberPleosA2uiSession(catalog: A2uiCatalog): PleosA2uiSession {
    val scope = rememberCoroutineScope()
    val session = remember(catalog, scope) { PleosA2uiSession(catalog, scope) }
    DisposableEffect(session) { onDispose { session.close() } }
    return session
}

/** The caller supplies PleosTheme. Empty sessions render nothing; errors have a localized fallback. */
@Composable
fun PleosA2uiContent(
    session: PleosA2uiSession,
    modifier: Modifier = Modifier,
    onAction: (A2uiClientEventMessage) -> Unit = {},
) {
    val surfaces by session.surfaces.collectAsState()
    val hasError by session.hasError.collectAsState()
    val currentOnAction by rememberUpdatedState(onAction)
    LaunchedEffect(session) { session.actions.collect { currentOnAction(it) } }
    Column(modifier) {
        if (hasError) {
            PleosA2uiError()
        } else {
            surfaces.forEach { surface ->
                key(surface.id) {
                    A2uiSurface(
                        surfaceModel = surface,
                        transitionSpec = null,
                        loadingContent = { Text(stringResource(R.string.pleos_a2ui_loading), style = PleosTextStyles.supporting) },
                        errorContent = { PleosA2uiError() },
                    )
                }
            }
        }
    }
}

@Composable
internal fun PleosA2uiError() {
    Text(stringResource(R.string.pleos_a2ui_error), style = PleosTextStyles.supporting)
}
