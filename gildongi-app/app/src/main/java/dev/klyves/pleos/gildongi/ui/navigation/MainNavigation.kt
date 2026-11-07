package dev.klyves.pleos.gildongi.ui.navigation

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import dev.klyves.pleos.gildongi.data.pleos.GildongiServiceState
import dev.klyves.pleos.gildongi.journey.JourneyContext
import dev.klyves.pleos.gildongi.ui.about.AboutDialog
import dev.klyves.pleos.gildongi.ui.about.AboutPage
import dev.klyves.pleos.gildongi.ui.home.HomeRoute
import dev.klyves.pleos.gildongi.vehicle.VehiclePresentation

@Composable
fun MainNavigation(
    modifier: Modifier = Modifier,
    journeyContext: JourneyContext? = null,
    services: GildongiServiceState = GildongiServiceState(),
    onVehiclePermission: () -> Unit = {},
    onReadVehicle: () -> Unit = {},
    onStopSpeech: () -> Unit = {},
    onVoiceCommand: () -> Unit = {},
) {
    val backStack = rememberNavBackStack(NavigationRoute.Home)
    val restoredAbout = remember { backStack.removeAll { it == NavigationRoute.About } }
    var aboutOpen by rememberSaveable { mutableStateOf(restoredAbout) }
    var aboutPage by rememberSaveable { mutableStateOf(AboutPage.INTRO) }
    var shownRevision by rememberSaveable { mutableStateOf(journeyContext?.revision ?: 0L) }
    LaunchedEffect(journeyContext?.revision) {
        val revision = journeyContext?.revision ?: 0L
        if (revision != shownRevision) {
            aboutOpen = false
            shownRevision = revision
        }
    }
    LaunchedEffect(services.presentation) {
        if (services.presentation in setOf(
                VehiclePresentation.MOVING,
                VehiclePresentation.SIGNAL_WAIT,
                VehiclePresentation.RESTRICTED,
            )
        ) {
            aboutOpen = false
        }
    }
    val navigateBack = {
        if (backStack.size > 1) {
            backStack.removeLastOrNull()
        }
        Unit
    }

    NavDisplay(
        modifier = modifier.fillMaxSize(),
        backStack = backStack,
        onBack = navigateBack,
        entryDecorators = listOf(
            rememberSaveableStateHolderNavEntryDecorator(),
            rememberViewModelStoreNavEntryDecorator(),
        ),
        entryProvider = entryProvider {
            entry<NavigationRoute.Home> {
                HomeRoute(
                    onAboutClick = {
                        if (services.presentation ==
                            VehiclePresentation.PARKED
                        ) {
                            aboutPage = AboutPage.INTRO
                            aboutOpen = true
                        }
                    },
                    journeyContext = journeyContext,
                    services = services,
                    onVehiclePermission = onVehiclePermission,
                    onReadVehicle = onReadVehicle,
                    onStopSpeech = onStopSpeech,
                    onVoiceCommand = onVoiceCommand,
                )
            }
        },
    )
    if (aboutOpen &&
        services.presentation == VehiclePresentation.PARKED
    ) {
        AboutDialog(
            onClose = {
                aboutOpen = false
                aboutPage = AboutPage.INTRO
            },
            page = aboutPage,
            onPageChange = { aboutPage = it },
        )
    }
}
