package dev.pleosws.ganeunjung.startup

import android.graphics.drawable.Animatable2
import android.graphics.drawable.AnimatedVectorDrawable
import android.graphics.drawable.Drawable
import android.widget.ImageView
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.res.ResourcesCompat
import androidx.core.view.doOnPreDraw
import dev.pleosws.ganeunjung.R
import kotlinx.coroutines.delay

/** Also supplies the launch animation on older Android versions and embedded hosts. */
@Composable
internal fun AppSplashScreen(animate: Boolean, onFinished: () -> Unit) {
    val finish by rememberUpdatedState(onFinished)
    val shouldAnimate by rememberUpdatedState(animate)
    // A missing drawable callback must never keep the user on the launch screen.
    LaunchedEffect(animate) {
        if (animate) delay(2_000)
        finish()
    }
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(contentAlignment = Alignment.Center) {
            AndroidView(
                modifier = Modifier.size(288.dp),
                factory = { context ->
                    val drawable = ResourcesCompat.getDrawable(
                        context.resources,
                        R.drawable.splash_ganeunjung,
                        context.theme,
                    ) as AnimatedVectorDrawable
                    drawable.registerAnimationCallback(object : Animatable2.AnimationCallback() {
                        override fun onAnimationEnd(drawable: Drawable) = finish()
                    })
                    ImageView(context).apply {
                        importantForAccessibility = ImageView.IMPORTANT_FOR_ACCESSIBILITY_NO
                        scaleType = ImageView.ScaleType.FIT_CENTER
                        setImageDrawable(drawable)
                        doOnPreDraw {
                            postOnAnimation { if (shouldAnimate) drawable.start() }
                        }
                    }
                },
                update = { view ->
                    // The native window owns playback when it is present; show its final frame below.
                    if (!animate) (view.drawable as? AnimatedVectorDrawable)?.stop()
                },
                onRelease = { view ->
                    (view.drawable as? AnimatedVectorDrawable)?.apply {
                        clearAnimationCallbacks()
                        stop()
                    }
                },
            )
        }
    }
}
