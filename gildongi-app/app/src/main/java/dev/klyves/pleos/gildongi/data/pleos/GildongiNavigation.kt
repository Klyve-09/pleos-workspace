package dev.klyves.pleos.gildongi.data.pleos

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.runtime.staticCompositionLocalOf
import dev.klyves.pleos.gildongi.BuildConfig
import dev.klyves.pleos.kakaonavi.KakaoNavigator
import dev.klyves.pleos.kakaonavi.NavigationDestination
import dev.klyves.pleos.kakaonavi.NavigationState
import dev.klyves.pleos.location.LocationState
import dev.klyves.pleos.location.PleosLocationClient
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

data class GildongiNavigationState(
    val journeyGeneration: Long = 0,
    val location: LocationState = LocationState.idle(),
    val navigation: NavigationState = NavigationState.stopped(),
)

val LocalGildongiNavigation = staticCompositionLocalOf<GildongiNavigation?> { null }
val LocalNavigationPermission = staticCompositionLocalOf<() -> Unit> { {} }

// Smaller Kakao zoom values show the area around the vehicle in more detail.
private const val HOME_MAP_ZOOM = 0.5f
private const val GUIDANCE_MAP_TILT = 25f

/** Foreground owner: one Pleos fix stream feeds the embedded Kakao map and guidance engine. */
class GildongiNavigation(
    private val context: Context,
    private val isParked: () -> Boolean,
    private val onLocation: (LocationState) -> Unit,
    private val onNavigation: (NavigationState, Boolean) -> Unit,
) : AutoCloseable {
    private val mutableState = MutableStateFlow(GildongiNavigationState())
    val state = mutableState.asStateFlow()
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

    fun canNavigate(): Boolean = active &&
        interactionAllowed &&
        hasPlatformPermission() &&
        state.value.location.phase == LocationState.Phase.AVAILABLE &&
        state.value.navigation.mapReady

    fun navigate(
        destination: NavigationDestination,
        generation: Long = state.value.journeyGeneration,
        stillAllowed: () -> Boolean = { true },
    ) {
        navigator.navigate(destination) {
            canNavigate() && generation == state.value.journeyGeneration && stillAllowed()
        }
    }

    fun stopGuidance() {
        if (active && interactionAllowed) navigator.stopGuidance()
    }

    fun showOverview() {
        if (active && interactionAllowed) navigator.showOverview()
    }

    fun followLocation() {
        if (active && interactionAllowed) navigator.followLocation()
    }

    fun showMarker(id: String) {
        if (canNavigate()) navigator.showMarker(id)
    }

    fun clearJourney() {
        mutableState.value = mutableState.value.copy(
            journeyGeneration = mutableState.value.journeyGeneration + 1,
        )
        navigator.stopGuidance(NavigationState.GuidanceEnd.JOURNEY_CHANGED)
    }

    fun retry() {
        if (!interactionAllowed) return
        permissionsChanged()
    }

    fun hasPlatformPermission(): Boolean =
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
