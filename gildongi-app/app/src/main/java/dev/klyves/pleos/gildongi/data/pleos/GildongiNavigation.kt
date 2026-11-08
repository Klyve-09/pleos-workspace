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
    val location: LocationState = LocationState.idle(),
    val navigation: NavigationState = NavigationState.stopped(),
)

val LocalGildongiNavigation = staticCompositionLocalOf<GildongiNavigation?> { null }
val LocalNavigationPermission = staticCompositionLocalOf<() -> Unit> { {} }

/** Foreground owner: one Pleos fix stream feeds the embedded Kakao map and guidance engine. */
class GildongiNavigation(private val context: Context) : AutoCloseable {
    private val mutableState = MutableStateFlow(GildongiNavigationState())
    val state = mutableState.asStateFlow()
    private var active = false
    private var interactionAllowed = false
    val navigator = KakaoNavigator(
        context,
        BuildConfig.KAKAO_NATIVE_APP_KEY,
        BuildConfig.VERSION_NAME,
    ) { navigation ->
        mutableState.value = mutableState.value.copy(navigation = navigation)
    }
    private val location = PleosLocationClient(
        context,
        object : PleosLocationClient.Listener {
            override fun onState(state: LocationState) {
                mutableState.value = mutableState.value.copy(location = state)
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
        if (hasPlatformPermission()) navigator.start()
    }

    fun permissionsChanged() {
        if (!active) return
        location.release()
        location.startUpdates()
        location.getLastKnownLocation()
        if (hasPlatformPermission()) {
            navigator.stop()
            navigator.start()
            mutableState.value.location.fix?.let(navigator::updateLocation)
        }
    }

    fun setInteractionAllowed(allowed: Boolean) {
        interactionAllowed = allowed
        navigator.setGesturesEnabled(allowed)
    }

    fun navigate(destination: NavigationDestination) {
        if (active && interactionAllowed && hasPlatformPermission()) navigator.navigate(destination)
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

    fun clearJourney() {
        navigator.stopGuidance()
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
