package dev.pleosws.ganeunjung.ui.home

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import dev.pleosws.designsystem.theme.PleosTheme
import dev.pleosws.ganeunjung.R

/** Decorative entrance animation, kept separate from the home content and its scroll state. */
@Composable
internal fun HomeBackground(modifier: Modifier = Modifier) {
    var entered by remember { mutableStateOf(false) }
    val progress by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = tween(durationMillis = 2_000, easing = FastOutSlowInEasing),
        label = "home background entrance",
    )
    LaunchedEffect(Unit) { entered = true }

    BoxWithConstraints(modifier = modifier.fillMaxSize().clipToBounds()) {
        // Use this window's shorter edge so the shape also fits wide vehicle displays.
        val size = minOf(maxWidth, maxHeight) * 1.5f
        Image(
            painter = painterResource(R.drawable.bg_home_diamond),
            contentDescription = null,
            colorFilter = ColorFilter.tint(
                PleosTheme.colors.informativePositive.copy(alpha = .12f),
            ),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .wrapContentSize(align = Alignment.TopCenter, unbounded = true)
                .requiredSize(size)
                .offset(x = maxWidth * .25f, y = maxHeight * .04f)
                .blur(radius = 35.dp, edgeTreatment = BlurredEdgeTreatment.Unbounded)
                .graphicsLayer {
                    rotationZ = (1f - progress) * 40f
                    scaleX = .4f + .6f * progress
                    scaleY = .4f + .6f * progress
                    alpha = progress
                },
        )
    }
}
