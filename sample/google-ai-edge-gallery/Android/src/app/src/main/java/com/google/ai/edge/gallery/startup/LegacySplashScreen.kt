/*
 * Copyright 2026 Google LLC
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.google.ai.edge.gallery.startup

import android.graphics.drawable.Animatable2
import android.graphics.drawable.AnimatedVectorDrawable
import android.graphics.drawable.Drawable
import android.widget.ImageView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.res.ResourcesCompat
import androidx.core.view.doOnPreDraw
import com.google.ai.edge.gallery.R
import kotlinx.coroutines.delay

/** Replays the launch animation on Android 11, which cannot animate the system splash icon. */
@Composable
internal fun LegacySplashScreen(onFinished: () -> Unit) {
  val currentOnFinished = rememberUpdatedState(onFinished)

  // The vector lasts about 2.6 seconds. Continue startup if its end callback is not delivered.
  LaunchedEffect(Unit) {
    delay(4_000)
    currentOnFinished.value()
  }

  Box(
    modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
    contentAlignment = Alignment.Center,
  ) {
    AndroidView(
      // Match the system splash icon size for Theme.SplashScreen without an icon background.
      modifier = Modifier.size(288.dp),
      factory = { context ->
        val animation =
          ResourcesCompat.getDrawable(
            context.resources,
            R.drawable.splash_screen_animated_icon,
            context.theme,
          ) as AnimatedVectorDrawable
        animation.registerAnimationCallback(
          object : Animatable2.AnimationCallback() {
            override fun onAnimationEnd(drawable: Drawable) {
              currentOnFinished.value()
            }
          }
        )
        ImageView(context).apply {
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
