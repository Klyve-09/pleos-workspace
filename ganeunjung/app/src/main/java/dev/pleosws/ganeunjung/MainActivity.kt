package dev.pleosws.ganeunjung

import android.animation.ValueAnimator
import android.content.Intent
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
import androidx.lifecycle.DEFAULT_ARGS_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.MutableCreationExtras
import dev.pleosws.ganeunjung.data.pleos.PleosSession
import dev.pleosws.ganeunjung.integration.gleo.JourneyGleoAction
import dev.pleosws.ganeunjung.journey.JourneyContextViewModel
import dev.pleosws.ganeunjung.startup.AppSplashScreen
import dev.pleosws.ganeunjung.startup.StartupViewModel
import dev.pleosws.ganeunjung.ui.GaneunjungApp
import dev.pleosws.ganeunjung.ui.theme.GaneunjungTheme

class MainActivity : ComponentActivity() {
    private val pleosSession by lazy { PleosSession(applicationContext) }
    private val startupViewModel: StartupViewModel by viewModels()
    private val journeyContext: JourneyContextViewModel by viewModels(
        extrasProducer = {
            // Protocol extras are validated by the adapter, never used as restored domain state.
            MutableCreationExtras(defaultViewModelCreationExtras).apply {
                this[DEFAULT_ARGS_KEY] = Bundle.EMPTY
            }
        },
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)
        // Recreating an Activity restores the applied context without replaying its Callback.
        if (savedInstanceState == null) JourneyGleoAction.handle(this, intent, journeyContext)
        // ViewModel survives rotation, while a restored task in a new process gets a new splash.
        val freshLaunch = startupViewModel.beginLaunch()
        val animateLaunch = freshLaunch && ValueAnimator.areAnimatorsEnabled()
        enableEdgeToEdge()
        // The starting window is background-only. Reveal the full Compose lockup immediately;
        // it also renders on embedded launchers that omit the system splash callback.
        splashScreen.setOnExitAnimationListener { splash -> splash.remove() }
        setContent {
            GaneunjungTheme {
                val journey by journeyContext.current.collectAsStateWithLifecycle()
                var appSplashFinished by remember {
                    mutableStateOf(!animateLaunch)
                }
                if (!appSplashFinished) {
                    AppSplashScreen(
                        animate = animateLaunch,
                        onFinished = { appSplashFinished = true },
                    )
                } else {
                    GaneunjungApp(journeyContext = journey)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        JourneyGleoAction.handle(this, intent, journeyContext)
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
