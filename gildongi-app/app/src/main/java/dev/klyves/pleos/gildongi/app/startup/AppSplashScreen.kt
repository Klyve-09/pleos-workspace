package dev.klyves.pleos.gildongi.app.startup

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import dev.klyves.pleos.gildongi.R
import kotlinx.coroutines.withTimeoutOrNull

/** The single branded launch screen on every supported Android version and embedded host. */
@Composable
internal fun AppSplashScreen(animate: Boolean, onFinished: () -> Unit) {
    val finish by rememberUpdatedState(onFinished)
    val scale = remember { Animatable(if (animate) .88f else 1f) }
    LaunchedEffect(animate) {
        if (animate) {
            // A stalled animation must never keep the user on the launch screen.
            withTimeoutOrNull(2_000) {
                scale.animateTo(1f, tween(durationMillis = 900, easing = FastOutSlowInEasing))
            }
        } else {
            scale.snapTo(1f)
        }
        finish()
    }
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize().safeDrawingPadding(),
            contentAlignment = Alignment.Center,
        ) {
            val logoWidth = minOf(580.dp, maxWidth * .72f, maxHeight * 2f)
            Image(
                painter = painterResource(
                    if (isSystemInDarkTheme()) {
                        R.drawable.ic_klyve_lockup_light
                    } else {
                        R.drawable.ic_klyve_lockup
                    },
                ),
                contentDescription = null,
                modifier = Modifier
                    .width(logoWidth)
                    .aspectRatio(58f / 16f)
                    .graphicsLayer {
                        scaleX = scale.value
                        scaleY = scale.value
                    },
            )
        }
    }
}
