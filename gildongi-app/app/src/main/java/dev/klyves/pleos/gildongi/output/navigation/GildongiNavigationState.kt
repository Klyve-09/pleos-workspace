package dev.klyves.pleos.gildongi.output.navigation

import dev.klyves.pleos.kakaonavi.NavigationState
import dev.klyves.pleos.location.LocationState

data class GildongiNavigationState(
    val journeyGeneration: Long = 0,
    val location: LocationState = LocationState.idle(),
    val navigation: NavigationState = NavigationState.stopped(),
)
