package dev.klyves.pleos.gildongi.a2ui.renderer

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.klyves.pleos.a2ui.PleosA2uiContent
import dev.klyves.pleos.a2ui.PleosA2uiProtocol
import dev.klyves.pleos.a2ui.rememberPleosA2uiSession
import dev.klyves.pleos.gildongi.a2ui.catalog.RecommendationResultComponent
import dev.klyves.pleos.gildongi.a2ui.catalog.gildongiResultCatalog
import dev.klyves.pleos.gildongi.output.recommendation.RecommendationAction
import dev.klyves.pleos.gildongi.ui.cards.CardText
import dev.klyves.pleos.gildongi.ui.cards.RecommendationCardBody
import org.json.JSONArray
import org.json.JSONObject

private const val RESULT_SURFACE = "verified-recommendation"

@Composable
internal fun GildongiResultSurface(
    cardId: Long,
    revision: Long,
    text: CardText,
    actions: List<RecommendationAction>,
    onAction: (RecommendationAction, Long, Long) -> Unit,
) {
    val session = rememberPleosA2uiSession(gildongiResultCatalog)
    val hasError by session.hasError.collectAsStateWithLifecycle()
    if (hasError) {
        LaunchedEffect(session) { session.close() }
        RecommendationCardBody(text, actions, { onAction(it, cardId, revision) })
    } else {
        LaunchedEffect(session, text, actions, revision) {
            val data = JSONObject()
                .put("kind", text.kind).put("title", text.title).put("body", text.body)
                .put("source", text.source)
                .put("position", text.position).put("photo", text.photo)
                .put("saved", text.saved).put("selected", text.selected)
                .put("overview", text.overview)
            val fields = RecommendationResultComponent.fields.map {
                it to
                    PleosA2uiProtocol.path("/$it")
            }
            val context = JSONObject().put(
                "card",
                cardId.toString(),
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
        PleosA2uiContent(
            session,
            Modifier.fillMaxWidth().testTag("recommendation-a2ui"),
        ) { event ->
            if (event.surfaceId == RESULT_SURFACE) {
                val action = RecommendationAction.entries.firstOrNull { it.name == event.type }
                val receivedCardId = (event.context["card"] as? String)?.toLongOrNull()
                val received = (event.context["revision"] as? String)?.toLongOrNull()
                if (action != null &&
                    receivedCardId == cardId &&
                    received == revision &&
                    action in actions
                ) {
                    onAction(action, cardId, received)
                }
            }
        }
    }
}
