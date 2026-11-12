package dev.klyves.pleos.gildongi.ui.home

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import dev.klyves.pleos.designsystem.theme.PleosTheme
import dev.klyves.pleos.gildongi.R
import dev.klyves.pleos.gildongi.output.presentation.label

/** A decorative klyve watermark, independent of the home content and its scroll state. */
@Composable
internal fun HomeBackground(modifier: Modifier = Modifier) {
    var entered by rememberSaveable { mutableStateOf(false) }
    val progress by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = tween(durationMillis = 1_100, easing = FastOutSlowInEasing),
        label = "home background entrance",
    )
    LaunchedEffect(Unit) { entered = true }

    BoxWithConstraints(modifier = modifier.fillMaxSize().clipToBounds()) {
        // Keep the mark in the lower right so the card leaves its peak and split visible.
        val size = minOf(maxWidth, maxHeight) * .8f
        Image(
            painter = painterResource(R.drawable.ic_klyve_mark),
            contentDescription = null,
            colorFilter = ColorFilter.tint(
                PleosTheme.colors.informativePositive.copy(alpha = .12f),
            ),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .requiredSize(size)
                .offset(x = size * .08f, y = size * .12f)
                .graphicsLayer {
                    translationY = (1f - progress) * 24.dp.toPx()
                    scaleX = .94f + .06f * progress
                    scaleY = .94f + .06f * progress
                    alpha = progress
                },
        )
    }
}
