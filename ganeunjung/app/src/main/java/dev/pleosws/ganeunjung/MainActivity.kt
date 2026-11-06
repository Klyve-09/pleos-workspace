package dev.pleosws.ganeunjung

import android.animation.ValueAnimator
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import dev.pleosws.ganeunjung.data.pleos.PleosSession
import dev.pleosws.ganeunjung.startup.AppSplashScreen
import dev.pleosws.ganeunjung.startup.StartupViewModel
import dev.pleosws.ganeunjung.startup.configureSystemSplashExit
import dev.pleosws.ganeunjung.ui.GaneunjungApp
import dev.pleosws.ganeunjung.ui.theme.GaneunjungTheme

class MainActivity : ComponentActivity() {
    private val pleosSession by lazy { PleosSession(applicationContext) }
    private val startupViewModel: StartupViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)
        // Embedded automotive launchers do not reliably display a native splash window.
        val useSystemSplash = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            !packageManager.hasSystemFeature(PackageManager.FEATURE_AUTOMOTIVE)
        // ViewModel survives rotation, while a restored task in a new process gets a new splash.
        val freshLaunch = startupViewModel.beginLaunch()
        val animateLaunch = freshLaunch && ValueAnimator.areAnimatorsEnabled()
        var systemSplashFinished by mutableStateOf(!useSystemSplash || !animateLaunch)
        var systemSplashPresented by mutableStateOf(false)
        if (useSystemSplash && freshLaunch) {
            configureSystemSplashExit(
                splashScreen,
                onPresented = { systemSplashPresented = true },
                onFinished = { systemSplashFinished = true },
            )
        }
        enableEdgeToEdge()
        setContent {
            GaneunjungTheme {
                // Render beneath the native window too: embedded launchers may omit that window.
                var appSplashFinished by remember {
                    mutableStateOf(!animateLaunch)
                }
                if (!appSplashFinished || !systemSplashFinished) {
                    AppSplashScreen(
                        animate = !systemSplashPresented,
                        onFinished = { appSplashFinished = true },
                    )
                } else {
                    GaneunjungApp()
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        pleosSession.start()
    }

    override fun onStop() {
        pleosSession.stop()
        super.onStop()
    }
}
