package dev.klyves.pleos.gildongi.data.pleos

import ai.pleos.playground.location.fused.FusedLocation
import ai.pleos.playground.navi.constants.NaviErrorCode
import ai.pleos.playground.navi.helper.NaviHelper
import ai.pleos.playground.navi.helper.listener.NaviHelperEventListener
import ai.pleos.playground.vehicle.Vehicle
import android.content.Context
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import androidx.annotation.MainThread
import timber.log.Timber

/** Owns the foreground screen's SDK bindings without requesting data or changing vehicle state. */
class PleosSession(context: Context) {
    private val applicationContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())

    private var started = false
    private var vehicle: Vehicle? = null
    private var navigation: NaviHelper? = null
    private var location: FusedLocation? = null
    private var navigationListenerAttached = false

    private val navigationListener = object : NaviHelperEventListener {
        override fun onError(errorCode: NaviErrorCode) {
            Timber.tag(TAG).w("Navigation service reported: %s", errorCode)
        }
    }

    /** Call from Activity.onStart; each SDK can be unavailable independently. */
    @MainThread
    fun start() {
        if (started) return
        started = true

        startVehicle()
        startNavigation()
        startLocationIfPermitted()
    }

    /** Call from Activity.onStop; no service binding or listener outlives the screen. */
    @MainThread
    fun stop() {
        if (!started) return
        started = false

        releaseLocation()
        releaseNavigation()
        releaseVehicle()
    }

    private fun startVehicle() {
        try {
            val client = Vehicle(applicationContext)
            vehicle = client
            client.initialize()
        } catch (error: Exception) {
            Timber.tag(TAG).w(error, "Vehicle service is unavailable.")
            releaseVehicle()
        }
    }

    private fun startNavigation() {
        try {
            val client = NaviHelper(applicationContext)
            navigation = client
            client.initialize(
                {
                    // The SDK may invoke callbacks on a binder thread, or after onStop.
                    mainHandler.post {
                        if (started && navigation === client && !navigationListenerAttached) {
                            try {
                                client.addListener(navigationListener)
                                navigationListenerAttached = true
                            } catch (error: Exception) {
                                Timber.tag(
                                    TAG,
                                ).w(error, "Could not observe navigation service events.")
                                releaseNavigation()
                            }
                        }
                    }
                },
                { error ->
                    mainHandler.post {
                        if (navigation === client) {
                            Timber.tag(TAG).w(error, "Navigation service is unavailable.")
                            releaseNavigation()
                        }
                    }
                },
            )
        } catch (error: Exception) {
            Timber.tag(TAG).w(error, "Could not initialize navigation service.")
            releaseNavigation()
        }
    }

    private fun startLocationIfPermitted() {
        if (applicationContext.checkSelfPermission(FUSED_LOCATION_PERMISSION) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        try {
            val client = FusedLocation(applicationContext)
            location = client
            if (!client.isSupported()) {
                releaseLocation()
                return
            }
            client.initialize()
            // Location callbacks will be registered by the feature that consumes them.
        } catch (error: Exception) {
            Timber.tag(TAG).w(error, "Location service is unavailable.")
            releaseLocation()
        }
    }

    private fun releaseVehicle() {
        val client = vehicle ?: return
        vehicle = null
        runCatching { client.release() }
            .onFailure { Timber.tag(TAG).w(it, "Could not release vehicle service.") }
    }

    private fun releaseNavigation() {
        val client = navigation ?: return
        navigation = null
        if (navigationListenerAttached) {
            navigationListenerAttached = false
            runCatching { client.removeListener(navigationListener) }
                .onFailure { Timber.tag(TAG).w(it, "Could not remove navigation listener.") }
        }
        runCatching { client.release() }
            .onFailure { Timber.tag(TAG).w(it, "Could not release navigation service.") }
    }

    private fun releaseLocation() {
        val client = location ?: return
        location = null
        runCatching { client.release() }
            .onFailure { Timber.tag(TAG).w(it, "Could not release location service.") }
    }

    companion object {
        const val FUSED_LOCATION_PERMISSION = "pleos.car.permission.FUSED_LOCATION"
        private const val TAG = "PleosSession"
    }
}
