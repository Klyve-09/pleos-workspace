package dev.pleosws.ganeunjung.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.pleosws.ganeunjung.journey.JourneyContext
import dev.pleosws.ganeunjung.ui.navigation.MainNavigation

@Composable
fun GaneunjungApp(journeyContext: JourneyContext? = null) {
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        MainNavigation(journeyContext = journeyContext)
    }
}
