package dev.klyves.pleos.gildongi.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.klyves.pleos.gildongi.context.journey.JourneyEntryState
import dev.klyves.pleos.gildongi.output.status.GildongiServiceState
import dev.klyves.pleos.gildongi.ui.navigation.MainNavigation

@Composable
fun GildongiApp(
    entry: JourneyEntryState = JourneyEntryState(),
    onRepeatEntryGuidance: () -> Unit = {},
    onEndJourney: () -> Unit = {},
    services: GildongiServiceState = GildongiServiceState(),
    onVehiclePermission: () -> Unit = {},
    onReadVehicle: () -> Unit = {},
    onStopSpeech: () -> Unit = {},
) {
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        MainNavigation(
            entry = entry,
            onRepeatEntryGuidance = onRepeatEntryGuidance,
            onEndJourney = onEndJourney,
            services = services,
            onVehiclePermission = onVehiclePermission,
            onReadVehicle = onReadVehicle,
            onStopSpeech = onStopSpeech,
        )
    }
}
