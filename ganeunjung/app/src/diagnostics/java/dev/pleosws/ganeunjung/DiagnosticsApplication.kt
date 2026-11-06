package dev.pleosws.ganeunjung

import android.os.StrictMode
import timber.log.Timber

class DiagnosticsApplication : GaneunjungApplication() {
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
        Timber.tag("GaneunjungDiagnostics").i("Runtime diagnostics are enabled.")
    }
}
