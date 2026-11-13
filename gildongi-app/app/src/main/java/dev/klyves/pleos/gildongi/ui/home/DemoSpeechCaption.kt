package dev.klyves.pleos.gildongi.ui.home

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.klyves.pleos.gildongi.BuildConfig

/** A recording aid: mirrors app TTS without starting speech or changing driving interaction. */
@Composable
internal fun DemoSpeechCaption(text: String?, modifier: Modifier = Modifier) {
    if (!BuildConfig.DEBUG || text.isNullOrBlank()) return

    BoxWithConstraints(
        modifier = modifier.widthIn(max = 1_200.dp).fillMaxWidth().testTag("demo-speech-caption"),
    ) {
        val compact = maxWidth < 700.dp
        Surface(
            shape = MaterialTheme.shapes.small,
            color = MaterialTheme.colorScheme.inverseSurface,
            contentColor = MaterialTheme.colorScheme.inverseOnSurface,
        ) {
            Text(
                text = text,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp),
                style = if (compact) {
                    MaterialTheme.typography.labelMedium
                } else {
                    MaterialTheme.typography.bodyLarge
                },
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
            )
        }
    }
}
