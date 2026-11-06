package dev.pleosws.ganeunjung.startup

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.view.View
import androidx.activity.ComponentActivity
import androidx.core.animation.doOnEnd
import androidx.core.splashscreen.SplashScreen
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Complete the native icon, fade the launch window, then let the home entrance begin. */
internal fun ComponentActivity.configureSystemSplashExit(
    splashScreen: SplashScreen,
    onPresented: () -> Unit,
    onFinished: () -> Unit,
) {
    var exitStarted = false
    splashScreen.setOnExitAnimationListener { splash ->
        exitStarted = true
        onPresented()
        val animate = ValueAnimator.areAnimatorsEnabled()
        val elapsed = System.currentTimeMillis() - splash.iconAnimationStartMillis
        val remaining = if (animate) {
            (splash.iconAnimationDurationMillis - elapsed).coerceIn(0L, 900L)
        } else {
            0L
        }
        lifecycleScope.launch {
            delay(remaining)
            ObjectAnimator.ofFloat(splash.view, View.ALPHA, 1f, 0f).apply {
                duration = if (animate) 180L else 0L
                doOnEnd {
                    splash.remove()
                    onFinished()
                }
                start()
            }
        }
    }
    // Some launchers omit the system splash. Content must still become visible in that case.
    lifecycleScope.launch {
        delay(1_500)
        if (!exitStarted) onFinished()
    }
}
