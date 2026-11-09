package dev.klyves.pleos.gildongi

import android.app.Application
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.util.Log
import timber.log.Timber

open class GildongiApplication : Application() {
    override fun getSystemService(name: String): Any? {
        // Pleos exposes a virtual cellular network without telephony. Kakao skips its LTE probe
        // when no phone service is returned, while the virtual network stays available to VHAL.
        if (name == TELEPHONY_SERVICE &&
            !packageManager.hasSystemFeature(PackageManager.FEATURE_TELEPHONY)
        ) {
            return null
        }
        return super.getSystemService(name)
    }

    override fun onCreate() {
        super.onCreate()
        val isDebuggable = applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0
        Timber.plant(if (isDebuggable) Timber.DebugTree() else ReleaseLogTree())
    }
}

private class ReleaseLogTree : Timber.Tree() {
    override fun isLoggable(tag: String?, priority: Int): Boolean = priority >= Log.WARN

    override fun log(priority: Int, tag: String?, message: String, t: Throwable?) {
        // Callers log fixed event descriptions. Keep exception messages and stack traces out of release.
        Log.println(priority, tag ?: "Gildongi", message.substringBefore('\n'))
    }
}
