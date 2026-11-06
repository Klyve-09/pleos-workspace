/*
 * Copyright 2025 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.android.developers.androidify.startup

import android.graphics.drawable.Animatable2
import android.graphics.drawable.AnimatedVectorDrawable
import android.graphics.drawable.Drawable
import android.widget.ImageView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.doOnPreDraw
import com.android.developers.androidify.R
import kotlinx.coroutines.delay

/** Replays the launch animation inside the app on devices without animated system splash screens. */
@Composable
internal fun LegacySplashScreen(onFinished: () -> Unit) {
    val currentOnFinished by rememberUpdatedState(onFinished)

    // The vector lasts one second. Avoid blocking startup if its completion callback is not delivered.
    LaunchedEffect(Unit) {
        delay(2_000)
        currentOnFinished()
    }

    Box(
        modifier = Modifier.fillMaxSize().background(Color.White),
        contentAlignment = Alignment.Center,
    ) {
        AndroidView(
            modifier = Modifier.size(432.dp),
            factory = { viewContext ->
                val animation = viewContext.getDrawable(R.drawable.splash_androidify) as AnimatedVectorDrawable
                animation.registerAnimationCallback(
                    object : Animatable2.AnimationCallback() {
                        override fun onAnimationEnd(drawable: Drawable) {
                            currentOnFinished()
                        }
                    },
                )
                ImageView(viewContext).apply {
                    contentDescription = viewContext.getString(R.string.app_name)
                    scaleType = ImageView.ScaleType.FIT_CENTER
                    setImageDrawable(animation)
                    doOnPreDraw { animation.start() }
                }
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
