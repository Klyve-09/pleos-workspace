package dev.klyves.pleos.gildongi.a2ui.renderer

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import dev.klyves.pleos.a2ui.PleosA2uiContent
import dev.klyves.pleos.a2ui.PleosA2uiProtocol
import dev.klyves.pleos.a2ui.rememberPleosA2uiSession
import dev.klyves.pleos.gildongi.a2ui.catalog.GildongiRecommendationComponent
import dev.klyves.pleos.gildongi.a2ui.catalog.gildongiRecommendationCatalog
import dev.klyves.pleos.gildongi.output.policy.VehiclePresentation
import dev.klyves.pleos.gildongi.ui.preview.HomePreviewCard
import org.json.JSONArray
import org.json.JSONObject

private const val SURFACE_ID = "recommendation-preview"

@Composable
internal fun GildongiRecommendationSurface(
    card: HomePreviewCard,
    isSaved: Boolean,
    index: Int,
    contextRevision: Long?,
    presentation: VehiclePresentation,
    onNext: () -> Unit,
    onSave: () -> Unit,
    modifier: Modifier,
    expanded: Boolean,
) {
    val session = rememberPleosA2uiSession(gildongiRecommendationCatalog)
    val data = JSONObject()
        .put("cardId", card.id)
        .put("title", stringResource(card.title))
        .put("body", stringResource(card.description))
        .put("category", stringResource(card.category))
        .put("saved", isSaved)
        .put("index", index)
        .put("contextRevision", contextRevision ?: 0L)
        .toString()
    LaunchedEffect(session, data, expanded) {
        session.setSurface(SURFACE_ID, recommendationComponents(expanded), JSONObject(data))
    }
    PleosA2uiContent(
        session = session,
        modifier = modifier.testTag("gildongi-a2ui-surface"),
        onAction = { event ->
            // Queued events from a former card, journey or restricted vehicle state cannot act.
            if (event.surfaceId == SURFACE_ID &&
                presentation == VehiclePresentation.PARKED &&
                contextRevision == null &&
                event.context["cardId"] == card.id &&
                (event.context["contextRevision"] as? Number)?.toLong() == 0L
            ) {
                when (event.type) {
                    "saveRecommendation" -> onSave()
                    "nextRecommendation" -> onNext()
                }
            }
        },
    )
}

private fun recommendationComponents(expanded: Boolean): JSONArray {
    val fields = listOf("cardId", "title", "body", "category", "saved", "index")
        .map { it to PleosA2uiProtocol.path("/$it") }
    val context = JSONObject()
        .put("cardId", PleosA2uiProtocol.path("/cardId"))
        .put("contextRevision", PleosA2uiProtocol.path("/contextRevision"))
    return JSONArray().put(
        PleosA2uiProtocol.component(
            "root",
            GildongiRecommendationComponent.name,
            *fields.toTypedArray(),
            "expanded" to expanded,
            "save" to PleosA2uiProtocol.event("saveRecommendation", context),
            "next" to PleosA2uiProtocol.event("nextRecommendation", context),
        ),
    )
}
