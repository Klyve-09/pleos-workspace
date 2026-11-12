package dev.klyves.pleos.gildongi.a2ui.catalog

import androidx.a2ui.compose.runtime.A2uiComponentProperties
import androidx.a2ui.compose.runtime.A2uiComponentScope
import androidx.a2ui.compose.runtime.A2uiProperty
import androidx.a2ui.compose.ui.A2uiComponent
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.klyves.pleos.a2ui.pleosA2uiCatalog
import dev.klyves.pleos.gildongi.ui.cards.RecommendationPreview

/** App-owned card schema and presentation, rendered through pleos/a2ui. */
internal object GildongiRecommendationComponent : A2uiComponent {
    override val name = "GildongiRecommendation"
    override val description = "Bundled recommendation with save and next actions."
    private val cardId = A2uiProperty.dynamicString("cardId", required = true)
    private val title = A2uiProperty.dynamicString("title", required = true)
    private val body = A2uiProperty.dynamicString("body", required = true)
    private val category = A2uiProperty.dynamicString("category", required = true)
    private val saved = A2uiProperty.dynamicBoolean("saved", required = true)
    private val index = A2uiProperty.dynamicNumber("index", required = true)
    private val expanded = A2uiProperty.booleanWithDefault("expanded", false)
    private val save = A2uiProperty.action("save", required = true)
    private val next = A2uiProperty.action("next", required = true)
    override val properties =
        listOf(cardId, title, body, category, saved, index, expanded, save, next)

    @Composable
    override fun A2uiComponentScope.isReady(properties: A2uiComponentProperties): Boolean =
        properties.bind(cardId) != null &&
            properties.bind(title) != null &&
            properties.bind(body) != null &&
            properties.bind(category) != null &&
            properties.bind(saved) != null &&
            properties.bind(index) != null

    @Composable
    override fun A2uiComponentScope.Content(
        properties: A2uiComponentProperties,
        modifier: Modifier,
    ) {
        val saveAction = checkNotNull(properties[save])
        val nextAction = checkNotNull(properties[next])
        RecommendationPreview(
            cardId = checkNotNull(properties.bind(cardId)),
            title = checkNotNull(properties.bind(title)),
            body = checkNotNull(properties.bind(body)),
            category = checkNotNull(properties.bind(category)),
            isSaved = checkNotNull(properties.bind(saved)),
            recommendationIndex = checkNotNull(properties.bind(index)).toInt(),
            onSave = { dispatchAction(saveAction) },
            onNext = { dispatchAction(nextAction) },
            expanded = properties[expanded] ?: false,
            modifier = modifier,
        )
    }
}

internal val gildongiRecommendationCatalog by lazy {
    pleosA2uiCatalog(
        catalogId = "urn:dev.klyves.pleos:gildongi:recommendation:v1",
        additionalComponents = listOf(GildongiRecommendationComponent),
    )
}
