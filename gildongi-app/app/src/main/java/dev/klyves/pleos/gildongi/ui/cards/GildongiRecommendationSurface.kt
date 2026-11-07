package dev.klyves.pleos.gildongi.ui.cards

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import dev.klyves.pleos.a2ui.PleosA2uiContent
import dev.klyves.pleos.a2ui.PleosA2uiProtocol
import dev.klyves.pleos.a2ui.pleosA2uiCatalog
import dev.klyves.pleos.a2ui.rememberPleosA2uiSession
import dev.klyves.pleos.gildongi.ui.home.HomeUiState
import dev.klyves.pleos.gildongi.vehicle.VehiclePresentation
import org.json.JSONArray
import org.json.JSONObject

private const val SURFACE_ID = "recommendation-preview"
private const val CATALOG_ID = "urn:dev.klyves.pleos:gildongi:recommendation:v1"

@Composable
internal fun GildongiRecommendationSurface(
    state: HomeUiState,
    onNext: () -> Unit,
    onSave: () -> Unit,
    modifier: Modifier,
    expanded: Boolean,
) {
    val catalog = remember {
        pleosA2uiCatalog(
            catalogId = CATALOG_ID,
            additionalComponents = listOf(GildongiRecommendationComponent),
        )
    }
    val session = rememberPleosA2uiSession(catalog)
    val data = JSONObject()
        .put("cardId", state.recommendation.id)
        .put("title", stringResource(state.recommendation.title))
        .put("body", stringResource(state.recommendation.description))
        .put("category", stringResource(state.recommendation.category))
        .put("saved", state.isRecommendationSaved)
        .put("index", state.recommendationIndex)
        .put("contextRevision", state.recommendationContext?.contextRevision ?: 0L)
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
                state.services.presentation == VehiclePresentation.PARKED &&
                state.recommendationContext == null &&
                !state.cardDismissed &&
                event.context["cardId"] == state.recommendation.id &&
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
