package dev.klyves.pleos.gildongi.ui.cards

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.klyves.pleos.designsystem.components.actions.PleosButton
import dev.klyves.pleos.designsystem.components.actions.PleosControlSize
import dev.klyves.pleos.designsystem.theme.PleosTheme
import dev.klyves.pleos.gildongi.R
import dev.klyves.pleos.gildongi.output.presentation.label
import dev.klyves.pleos.gildongi.output.recommendation.RecommendationAction

internal data class CardText(
    val kind: String,
    val title: String,
    val body: String,
    val source: String = "",
    val position: String = "",
    val photo: String = "",
    val saved: Boolean = false,
    val selected: Boolean = false,
    val overview: String = "",
)

@Composable
internal fun RecommendationCardBody(
    text: CardText,
    actions: List<RecommendationAction>,
    onAction: (RecommendationAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = PleosTheme.colors
    Surface(
        modifier.fillMaxWidth().testTag("recommendation-result"),
        shape = MaterialTheme.shapes.large,
        color = colors.surface,
        border = BorderStroke(1.dp, colors.border),
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(text.kind, style = MaterialTheme.typography.labelLarge)
            Text(
                text.title,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.testTag("recommendation-title"),
            )
            Text(text.body, style = MaterialTheme.typography.bodyMedium)
            if (text.source.isNotBlank()) {
                Text(
                    text.source,
                    style = MaterialTheme.typography.labelSmall,
                )
            }
            LocalCardPhoto.current?.takeIf { it.key == text.photo }?.let {
                RecommendationPhotoImage(it.photo, text.title)
            }
            if (text.overview.isNotBlank()) {
                Text(
                    text.overview,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (text.saved) {
                Text(
                    stringResource(R.string.home_saved),
                    Modifier.testTag("recommendation-saved"),
                )
            }
            if (text.selected) {
                Text(
                    stringResource(R.string.recommendation_selected),
                    Modifier.testTag("recommendation-selected"),
                )
            }
            if (actions.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    actions.forEach { action ->
                        val label = when (action) {
                            RecommendationAction.SAVE -> R.string.home_save
                            RecommendationAction.NEXT -> R.string.home_next
                            RecommendationAction.READ -> R.string.recommendation_read
                            RecommendationAction.SHOW_ON_MAP -> R.string.recommendation_show_on_map
                            RecommendationAction.SELECT -> R.string.recommendation_select
                        }
                        PleosButton(
                            stringResource(label),
                            { onAction(action) },
                            Modifier.testTag(action.tag),
                            size = PleosControlSize.Small,
                        )
                    }
                }
            }
            if (text.position.isNotBlank()) {
                Text(
                    text.position,
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        }
    }
}
