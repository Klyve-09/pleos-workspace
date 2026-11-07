package dev.klyves.pleos.gildongi

import android.os.StrictMode
import timber.log.Timber

class DiagnosticsApplication : GildongiApplication() {
    override fun onCreate() {
        super.onCreate()
        StrictMode.setThreadPolicy(
            StrictMode.ThreadPolicy.Builder()
                .detectAll()
                .penaltyLog()
                .build(),
        )
        StrictMode.setVmPolicy(
            StrictMode.VmPolicy.Builder()
                .detectAll()
                .penaltyLog()
                .build(),
        )
        Timber.tag("GildongiDiagnostics").i("Runtime diagnostics are enabled.")
    }
}
