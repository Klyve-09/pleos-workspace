package dev.klyves.pleos.gildongi.ui.cards

import androidx.a2ui.compose.runtime.A2uiComponentProperties
import androidx.a2ui.compose.runtime.A2uiComponentScope
import androidx.a2ui.compose.runtime.A2uiProperty
import androidx.a2ui.compose.ui.A2uiComponent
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.klyves.pleos.a2ui.PleosA2uiContent
import dev.klyves.pleos.a2ui.PleosA2uiProtocol
import dev.klyves.pleos.a2ui.pleosA2uiCatalog
import dev.klyves.pleos.a2ui.rememberPleosA2uiSession
import dev.klyves.pleos.designsystem.components.actions.PleosButton
import dev.klyves.pleos.designsystem.components.actions.PleosControlSize
import dev.klyves.pleos.designsystem.theme.PleosTheme
import dev.klyves.pleos.gildongi.R
import dev.klyves.pleos.gildongi.recommendation.RecommendationAction
import dev.klyves.pleos.gildongi.recommendation.RecommendationCard
import dev.klyves.pleos.gildongi.recommendation.RecommendationCardEntry
import dev.klyves.pleos.gildongi.recommendation.RecommendationOutput
import org.json.JSONArray
import org.json.JSONObject

private const val RESULT_SURFACE = "verified-recommendation"
private val resultCatalog by lazy {
    pleosA2uiCatalog(
        catalogId = "urn:dev.klyves.pleos:gildongi:results:v1",
        additionalComponents = listOf(RecommendationResultComponent),
    )
}

private data class CardText(
    val kind: String,
    val title: String,
    val body: String,
    val source: String = "",
    val position: String = "",
    val photo: String = "",
    val saved: Boolean = false,
    val selected: Boolean = false,
)

@Composable
internal fun GildongiResultSurface(
    entry: RecommendationCardEntry,
    output: RecommendationOutput,
    onAction: (RecommendationAction, Long, Long) -> Unit,
) {
    val position = if (output.count > 1) {
        stringResource(R.string.home_card_position, output.position, output.count)
    } else {
        ""
    }
    val card = entry.card
    val text = when (card) {
        is RecommendationCard.Place -> {
            val place = card.place.place
            val photo = remember(place) { RecommendationPhoto.forPlace(place) }
            val detour = card.place.detour
            val facts = detour?.let {
                stringResource(R.string.recommendation_detour, it.meters, it.seconds)
            } ?: stringResource(
                R.string.recommendation_road,
                card.place.road.meters,
                card.place.road.seconds,
            )
            val kind = if (card.category.commute) {
                R.string.recommendation_places
            } else {
                R.string.recommendation_stop
            }
            CardText(
                stringResource(kind),
                place.name,
                listOf(
                    stringResource(card.category.label),
                    place.address,
                    facts,
                    if (place.isMappable) "" else stringResource(R.string.recommendation_unmapped),
                )
                    .filter(String::isNotBlank).joinToString("\n"),
                stringResource(R.string.recommendation_kakao_source),
                position,
                photo?.name.orEmpty(),
                output.saved,
                output.selected,
            )
        }
        is RecommendationCard.Summary -> CardText(
            stringResource(R.string.recommendation_summary),
            card.destination,
            listOfNotNull(
                stringResource(
                    R.string.recommendation_remaining,
                    card.remainingMeters,
                    card.remainingSeconds,
                ),
                card.rangeMeters?.let { stringResource(R.string.recommendation_range, it / 1000f) },
            ).joinToString("\n"),
            stringResource(R.string.recommendation_summary_source),
            position,
        )
        is RecommendationCard.Checklist -> CardText(
            stringResource(R.string.recommendation_checklist),
            stringResource(R.string.recommendation_saved_places),
            card.names.joinToString("\n") { "• $it" },
            position = position,
        )
    }
    val actions = buildList {
        if (card is RecommendationCard.Place) {
            if (!output.saved) add(RecommendationAction.SAVE)
            if (output.canShowOnMap) add(RecommendationAction.SHOW_ON_MAP)
            if (output.canConfirmDestination) add(RecommendationAction.SELECT)
        }
        if (card !is RecommendationCard.Checklist && output.canRead) add(RecommendationAction.READ)
        if (output.count > 1) add(RecommendationAction.NEXT)
    }

    val session = rememberPleosA2uiSession(resultCatalog)
    val hasError by session.hasError.collectAsStateWithLifecycle()
    val revision = output.actionRevision
    if (hasError) {
        LaunchedEffect(session) { session.close() }
        RecommendationCardBody(text, actions, { onAction(it, entry.id, revision) })
    } else {
        LaunchedEffect(session, text, actions, revision) {
            val data = JSONObject()
                .put("kind", text.kind).put("title", text.title).put("body", text.body)
                .put("source", text.source).put("position", text.position).put("photo", text.photo)
                .put("saved", text.saved).put("selected", text.selected)
            val fields = RecommendationResultComponent.fields.map {
                it to
                    PleosA2uiProtocol.path("/$it")
            }
            val context = JSONObject().put(
                "card",
                entry.id.toString(),
            ).put("revision", revision.toString())
            val events = actions.map { it.name to PleosA2uiProtocol.event(it.name, context) }
            session.setSurface(
                RESULT_SURFACE,
                JSONArray().put(
                    PleosA2uiProtocol.component(
                        "root",
                        RecommendationResultComponent.name,
                        *(fields + events).toTypedArray(),
                    ),
                ),
                data,
            )
        }
        PleosA2uiContent(session, Modifier.fillMaxWidth().testTag("recommendation-a2ui")) { event ->
            if (event.surfaceId == RESULT_SURFACE) {
                val action = RecommendationAction.entries.firstOrNull { it.name == event.type }
                val cardId = (event.context["card"] as? String)?.toLongOrNull()
                val received = (event.context["revision"] as? String)?.toLongOrNull()
                if (action != null &&
                    cardId == entry.id &&
                    received == revision &&
                    action in actions
                ) {
                    onAction(action, cardId, received)
                }
            }
        }
    }
}

private object RecommendationResultComponent : A2uiComponent {
    override val name = "GildongiRecommendationResult"
    override val description = "A recommendation card assembled by Gildongi."
    private val kind = A2uiProperty.dynamicString("kind", required = true)
    private val title = A2uiProperty.dynamicString("title", required = true)
    private val body = A2uiProperty.dynamicString("body", required = true)
    private val source = A2uiProperty.dynamicString("source")
    private val position = A2uiProperty.dynamicString("position")
    private val photo = A2uiProperty.dynamicString("photo")
    private val saved = A2uiProperty.dynamicBoolean("saved")
    private val selected = A2uiProperty.dynamicBoolean("selected")
    private val actions = RecommendationAction.entries.associateWith {
        A2uiProperty.action(it.name)
    }
    val fields = listOf("kind", "title", "body", "source", "position", "photo", "saved", "selected")
    override val properties = listOf(kind, title, body, source, position, photo, saved, selected) +
        actions.values

    @Composable
    override fun A2uiComponentScope.isReady(properties: A2uiComponentProperties): Boolean =
        properties.bind(kind) != null &&
            properties.bind(title) != null &&
            properties.bind(body) != null

    @Composable
    override fun A2uiComponentScope.Content(
        properties: A2uiComponentProperties,
        modifier: Modifier,
    ) {
        val text = CardText(
            properties.bind(kind).orEmpty(),
            properties.bind(title).orEmpty(),
            properties.bind(body).orEmpty(),
            properties.bind(source).orEmpty(),
            properties.bind(position).orEmpty(),
            properties.bind(photo).orEmpty(),
            properties.bind(saved) == true,
            properties.bind(selected) == true,
        )
        val allowed = actions.mapNotNull { (action, property) ->
            properties[property]?.let { action to it }
        }.toMap()
        RecommendationCardBody(
            text,
            allowed.keys.toList(),
            { action -> allowed[action]?.let { dispatchAction(it) } },
            modifier,
        )
    }
}

@Composable
private fun RecommendationCardBody(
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
            RecommendationPhoto.entries.firstOrNull { it.name == text.photo }?.let {
                RecommendationPhotoImage(it, text.title)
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
