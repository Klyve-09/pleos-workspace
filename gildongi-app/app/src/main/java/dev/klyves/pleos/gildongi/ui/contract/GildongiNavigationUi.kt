package dev.klyves.pleos.gildongi.ui.contract

import com.kakaomobility.knsdk.map.knmapview.KNMapView
import dev.klyves.pleos.gildongi.output.navigation.GildongiNavigationState
import dev.klyves.pleos.kakaonavi.NavigationDestination
import kotlinx.coroutines.flow.StateFlow

interface GildongiNavigationUi {
    val state: StateFlow<GildongiNavigationState>
    fun hasPlatformPermission(): Boolean
    fun retry()
    fun stopGuidance()
    fun showOverview()
    fun followLocation()
    fun navigate(
        destination: NavigationDestination,
        generation: Long,
        stillAllowed: () -> Boolean = { true },
    )
    fun attachMap(view: KNMapView, night: Boolean)
    fun detachMap(view: KNMapView)
}
