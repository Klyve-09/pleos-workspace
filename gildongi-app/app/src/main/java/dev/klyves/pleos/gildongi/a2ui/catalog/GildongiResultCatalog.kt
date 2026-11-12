package dev.klyves.pleos.gildongi.a2ui.catalog

import androidx.a2ui.compose.runtime.A2uiComponentProperties
import androidx.a2ui.compose.runtime.A2uiComponentScope
import androidx.a2ui.compose.runtime.A2uiProperty
import androidx.a2ui.compose.ui.A2uiComponent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import dev.klyves.pleos.a2ui.pleosA2uiCatalog
import dev.klyves.pleos.gildongi.output.recommendation.RecommendationAction
import dev.klyves.pleos.gildongi.ui.cards.CardText
import dev.klyves.pleos.gildongi.ui.cards.RecommendationCardBody

internal val gildongiResultCatalog by lazy {
    pleosA2uiCatalog(
        catalogId = "urn:dev.klyves.pleos:gildongi:results:v1",
        additionalComponents = listOf(RecommendationResultComponent),
    )
}

internal object RecommendationResultComponent : A2uiComponent {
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
    private val overview = A2uiProperty.dynamicString("overview")
    private val actions = RecommendationAction.entries.associateWith {
        A2uiProperty.action(it.name)
    }
    val fields = listOf(
        "kind",
        "title",
        "body",
        "source",
        "position",
        "photo",
        "saved",
        "selected",
        "overview",
    )
    override val properties = listOf(
        kind,
        title,
        body,
        source,
        position,
        photo,
        saved,
        selected,
        overview,
    ) + actions.values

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
            properties.bind(overview).orEmpty(),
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
