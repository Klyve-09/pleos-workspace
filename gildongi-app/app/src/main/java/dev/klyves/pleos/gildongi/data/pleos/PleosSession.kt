package dev.klyves.pleos.gildongi.data.pleos

import ai.pleos.playground.navi.constants.NaviErrorCode
import ai.pleos.playground.navi.helper.NaviHelper
import ai.pleos.playground.navi.helper.listener.NaviHelperEventListener
import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.annotation.MainThread
import timber.log.Timber

/** Owns the foreground screen's SDK bindings without requesting data or changing vehicle state. */
class PleosSession(context: Context) {
    private val applicationContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())

    private var started = false
    private var navigation: NaviHelper? = null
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

        startNavigation()
    }

    /** Call from Activity.onStop; no service binding or listener outlives the screen. */
    @MainThread
    fun stop() {
        if (!started) return
        started = false

        releaseNavigation()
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

    companion object {
        private const val TAG = "PleosSession"
    }
}
