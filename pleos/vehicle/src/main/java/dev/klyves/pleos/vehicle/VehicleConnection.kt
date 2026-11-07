package dev.klyves.pleos.vehicle

import ai.pleos.playground.vehicle.Vehicle
import android.content.Context

/** One SDK owner, also usable by samples that call additional typed APIs directly. */
class VehicleConnection(context: Context) : AutoCloseable {
    val api = Vehicle(context.applicationContext)
    var isInitialized = false
        private set

    fun initialize() {
        if (isInitialized) return
        try {
            api.initialize()
            isInitialized = true
        } catch (error: Exception) {
            runCatching { api.release() }
            throw error
        }
    }

    override fun close() {
        if (!isInitialized) return
        isInitialized = false
        api.release()
    }
}
