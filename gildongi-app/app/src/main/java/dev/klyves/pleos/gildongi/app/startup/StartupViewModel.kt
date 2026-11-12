package dev.klyves.pleos.gildongi.app.startup

import androidx.lifecycle.ViewModel

/** Retains completion across configuration changes, but permits a new process to show its splash. */
internal class StartupViewModel : ViewModel() {
    private var launchStarted = false

    fun beginLaunch(): Boolean {
        val firstLaunch = !launchStarted
        launchStarted = true
        return firstLaunch
    }
}
