package ai.pleos.playground.location.fused.sample.location

import dev.klyves.pleos.location.PleosLocationClient
import ai.pleos.playground.location.fused.model.ProximityAlertEvent
import ai.pleos.playground.location.fused.model.ProximityAlertRequest
import ai.pleos.playground.location.fused.model.LocationData
import android.annotation.SuppressLint
import android.location.provider.ProviderProperties
import android.location.Location
import android.location.LocationManager
import android.content.Context
import android.os.SystemClock
import android.util.Log
import java.io.File

class FusedLocationClient(
    context: Context,
    private val callback: Callback
) {

    interface Callback {
        fun onLocationChanged(location: LocationData?)
        fun onError(exception: Exception)
        fun onProximityAlertRegistered(alertId: String)
        fun onProximityTransition(event: ProximityAlertEvent)
        fun onProximityAlertError(exception: Exception)
    }

    private val fusedLocation = PleosLocationClient(
        context.applicationContext,
        object : PleosLocationClient.Listener {
            override fun onLocationChanged(location: LocationData?) = callback.onLocationChanged(location)
            override fun onError(error: Exception) = callback.onError(error)
            override fun onProximityAlertRegistered(alertId: String) = callback.onProximityAlertRegistered(alertId)
            override fun onProximityTransition(event: ProximityAlertEvent) = callback.onProximityTransition(event)
            override fun onProximityAlertError(error: Exception) = callback.onProximityAlertError(error)
        },
    )
    private val locationManager =
        context.applicationContext.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    private var isInitialized = false
    private var isSubscribed = false
    private var isMockProviderReady = false
    private val mockProviderMarker =
        File(context.applicationContext.noBackupFilesDir, "mock-gps-provider")

    fun isSupported(): Boolean {
        return fusedLocation.isSupported().also {
            Log.i(TAG, "Fused Location Service isSupported: $it")
        }
    }

    fun initialize() {
        if (isInitialized) return

        removeMockProvider()
        check(fusedLocation.initialize()) { "FusedLocation initialization is unavailable." }
        isInitialized = true
    }

    fun startUpdates() {
        check(isInitialized) { "FusedLocationClient must be initialized before use." }
        if (isSubscribed) return

        fusedLocation.startUpdates()
        isSubscribed = true
    }

    fun stopUpdates() {
        if (!isSubscribed) return

        fusedLocation.stopUpdates()
        isSubscribed = false
    }

    fun getLastKnownLocation() {
        check(isInitialized) { "FusedLocationClient must be initialized before use." }
        fusedLocation.getLastKnownLocation()
    }

    fun addProximityAlert(request: ProximityAlertRequest) {
        check(isInitialized) { "FusedLocationClient must be initialized before use." }
        fusedLocation.addProximityAlert(request)
    }

    fun removeProximityAlert(alertId: String) {
        fusedLocation.removeProximityAlert(alertId)
    }

    fun setMockLocation(latitude: Double, longitude: Double) {
        runCatching {
            prepareMockProvider()
            val location = Location(LocationManager.GPS_PROVIDER).apply {
                this.latitude = latitude
                this.longitude = longitude
                accuracy = 5f
                time = System.currentTimeMillis()
                elapsedRealtimeNanos = SystemClock.elapsedRealtimeNanos()
            }
            locationManager.setTestProviderLocation(LocationManager.GPS_PROVIDER, location)
        }.onFailure { error ->
            callback.onError(error as? Exception ?: Exception(error))
        }
    }

    fun release() {
        if (!isInitialized) return

        stopUpdates()
        fusedLocation.release()
        removeMockProvider()
        isInitialized = false
    }

    @SuppressLint("InlinedApi")
    private fun prepareMockProvider() {
        if (!isMockProviderReady) {
            runCatching {
                locationManager.addTestProvider(
                    LocationManager.GPS_PROVIDER,
                    false,
                    true,
                    false,
                    false,
                    true,
                    true,
                    true,
                    ProviderProperties.POWER_USAGE_LOW,
                    ProviderProperties.ACCURACY_FINE,
                )
            }.onFailure { error ->
                if (error !is IllegalArgumentException) throw error
            }
            mockProviderMarker.createNewFile()
            locationManager.setTestProviderEnabled(LocationManager.GPS_PROVIDER, true)
            isMockProviderReady = true
        }
    }

    private fun removeMockProvider() {
        if (!isMockProviderReady && !mockProviderMarker.exists()) return

        runCatching {
            locationManager.removeTestProvider(LocationManager.GPS_PROVIDER)
            check(!mockProviderMarker.exists() || mockProviderMarker.delete()) {
                "Could not clear mock location provider state."
            }
            isMockProviderReady = false
        }.onFailure {
            Log.w(TAG, "Failed to remove mock location provider", it)
        }
    }

    private companion object {
        const val TAG = "FusedLocationSample"
    }
}
