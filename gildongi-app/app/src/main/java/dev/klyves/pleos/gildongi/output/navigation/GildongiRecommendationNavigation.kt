package dev.klyves.pleos.gildongi.output.navigation

import dev.klyves.pleos.kakaonavi.MapMarker
import dev.klyves.pleos.kakaonavi.NavigationDestination
import kotlinx.coroutines.flow.StateFlow

/** Output actions depend on this port, never on the Activity's concrete SDK owner. */
internal interface GildongiRecommendationNavigation {
    val state: StateFlow<GildongiNavigationState>
    fun canNavigate(): Boolean
    fun showMarker(id: String)
    fun setMarkers(markers: List<MapMarker>, selectedId: String?)
    fun setMarkerListener(listener: (String, Int) -> Unit)
    fun navigate(destination: NavigationDestination, generation: Long, stillAllowed: () -> Boolean)
}
