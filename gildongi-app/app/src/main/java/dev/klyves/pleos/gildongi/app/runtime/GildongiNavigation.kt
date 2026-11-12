package dev.klyves.pleos.gildongi.app.runtime

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import com.kakaomobility.knsdk.map.knmapview.KNMapView
import dev.klyves.pleos.gildongi.BuildConfig
import dev.klyves.pleos.gildongi.context.model.GuidanceEnd
import dev.klyves.pleos.gildongi.output.navigation.GildongiNavigationState
import dev.klyves.pleos.gildongi.output.navigation.GildongiRecommendationNavigation
import dev.klyves.pleos.gildongi.ui.contract.GildongiNavigationUi
import dev.klyves.pleos.kakaonavi.KakaoNavigator
import dev.klyves.pleos.kakaonavi.MapMarker
import dev.klyves.pleos.kakaonavi.NavigationDestination
import dev.klyves.pleos.kakaonavi.NavigationState
import dev.klyves.pleos.location.LocationState
import dev.klyves.pleos.location.PleosLocationClient
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

// Smaller Kakao zoom values show the area around the vehicle in more detail.
private const val HOME_MAP_ZOOM = 0.5f
private const val GUIDANCE_MAP_TILT = 25f

/** Foreground owner: one Pleos fix stream feeds the embedded Kakao map and guidance engine. */
internal class GildongiNavigation(
    private val context: Context,
    private val isParked: () -> Boolean,
    private val onLocation: (LocationState) -> Unit,
    private val onNavigation: (NavigationState, Boolean) -> Unit,
) : AutoCloseable,
    GildongiRecommendationNavigation,
    GildongiNavigationUi {
    private val mutableState = MutableStateFlow(GildongiNavigationState())
    override val state = mutableState.asStateFlow()
    private var active = false
    private val interactionAllowed get() = isParked()
    val navigator = KakaoNavigator(
        context,
        BuildConfig.KAKAO_NATIVE_APP_KEY,
        BuildConfig.VERSION_NAME,
        HOME_MAP_ZOOM,
        GUIDANCE_MAP_TILT,
        { navigation ->
            mutableState.value = mutableState.value.copy(navigation = navigation)
            onNavigation(navigation, hasPlatformPermission())
        },
    ).apply { setGesturesEnabled(false) }
    private val location = PleosLocationClient(
        context,
        object : PleosLocationClient.Listener {
            override fun onState(state: LocationState) {
                mutableState.value = mutableState.value.copy(location = state)
                onLocation(state)
                if (state.phase == LocationState.Phase.AVAILABLE) {
                    navigator.updateLocation(state.fix)
                }
            }
        },
    )

    fun start() {
        if (active) return
        active = true
        location.startUpdates()
        location.getLastKnownLocation()
        if (hasPlatformPermission()) {
            navigator.start()
        } else {
            onNavigation(navigator.state, false)
        }
    }

    fun permissionsChanged() {
        if (!active) return
        location.release()
        location.startUpdates()
        location.getLastKnownLocation()
        navigator.stop()
        if (hasPlatformPermission()) navigator.start()
    }

    fun setInteractionAllowed(allowed: Boolean) {
        navigator.setGesturesEnabled(allowed)
    }

    override fun canNavigate(): Boolean = active &&
        interactionAllowed &&
        hasPlatformPermission() &&
        state.value.location.phase == LocationState.Phase.AVAILABLE &&
        state.value.navigation.mapReady

    override fun navigate(
        destination: NavigationDestination,
        generation: Long,
        stillAllowed: () -> Boolean,
    ) {
        navigator.navigate(destination) {
            canNavigate() && generation == state.value.journeyGeneration && stillAllowed()
        }
    }

    override fun stopGuidance() {
        if (active && interactionAllowed) navigator.stopGuidance()
    }

    override fun showOverview() {
        if (active && interactionAllowed) navigator.showOverview()
    }

    override fun followLocation() {
        if (active && interactionAllowed) navigator.followLocation()
    }

    override fun showMarker(id: String) {
        if (canNavigate()) navigator.showMarker(id)
    }

    override fun setMarkers(markers: List<MapMarker>, selectedId: String?) =
        navigator.setMarkers(markers, selectedId)
    override fun setMarkerListener(listener: (String, Int) -> Unit) =
        navigator.setMarkerListener(listener)
    override fun attachMap(view: KNMapView, night: Boolean) = navigator.attachMap(view, night)
    override fun detachMap(view: KNMapView) = navigator.detachMap(view)

    fun clearJourney() {
        mutableState.value = mutableState.value.copy(
            journeyGeneration = mutableState.value.journeyGeneration + 1,
        )
        navigator.stopGuidance(NavigationState.GuidanceEnd.JOURNEY_CHANGED)
    }

    override fun retry() {
        if (!interactionAllowed) return
        permissionsChanged()
    }

    override fun hasPlatformPermission(): Boolean =
        context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    fun stop() {
        if (!active) return
        active = false
        location.release()
        navigator.stop()
    }

    override fun close() = stop()
}
