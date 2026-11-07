package dev.klyves.pleos.gildongi.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.klyves.pleos.gildongi.data.pleos.GildongiServiceState
import dev.klyves.pleos.gildongi.journey.JourneyContext
import dev.klyves.pleos.gildongi.ui.navigation.MainNavigation

@Composable
fun GildongiApp(
    journeyContext: JourneyContext? = null,
    services: GildongiServiceState = GildongiServiceState(),
    onVehiclePermission: () -> Unit = {},
    onReadVehicle: () -> Unit = {},
    onStopSpeech: () -> Unit = {},
    onVoiceCommand: () -> Unit = {},
) {
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        MainNavigation(
            journeyContext = journeyContext,
            services = services,
            onVehiclePermission = onVehiclePermission,
            onReadVehicle = onReadVehicle,
            onStopSpeech = onStopSpeech,
            onVoiceCommand = onVoiceCommand,
        )
    }
}
