package dev.pleosws.ganeunjung

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import dev.pleosws.ganeunjung.data.pleos.PleosSession
import dev.pleosws.ganeunjung.ui.GaneunjungApp
import dev.pleosws.ganeunjung.ui.theme.GaneunjungTheme

class MainActivity : ComponentActivity() {
    private val pleosSession by lazy { PleosSession(applicationContext) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            GaneunjungTheme {
                GaneunjungApp()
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
