package com.example.a2uisample.ui

import android.content.res.Configuration
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.a2ui.A2uiSurface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory

/**
 * Core screen of the app.
 */
@Composable
internal fun AgenticUiScreen() {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val languageTags = configuration.locales.toLanguageTags()
    // A locale change also needs localized examples and a new Claude system prompt.
    val factory = remember(context, languageTags) {
        val resources = context.createConfigurationContext(Configuration(configuration)).resources
        viewModelFactory { initializer { AgenticUiViewModel(resources) } }
    }
    val viewModel: AgenticUiViewModel = viewModel(key = languageTags, factory = factory)
    val surfaces by viewModel.surfaces.collectAsStateWithLifecycle()

    Scaffold { innerPadding ->
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
        ) {
            // Render every surface the agent has created.
            surfaces.forEach { surface ->
                key(surface.id) {
                    A2uiSurface(surfaceModel = surface)
                }
            }
        }
    }
}
