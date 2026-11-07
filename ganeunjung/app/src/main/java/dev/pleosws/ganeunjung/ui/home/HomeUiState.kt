package dev.pleosws.ganeunjung.ui.home

import androidx.annotation.StringRes
import dev.pleosws.ganeunjung.R

data class HomeUiState(
    val recommendationIndex: Int = 0,
    val savedRecommendationIds: Set<String> = emptySet(),
) {
    val recommendation: HomePreviewCard get() = HomePreviewCards[recommendationIndex]
    val isRecommendationSaved: Boolean get() = recommendation.id in savedRecommendationIds
}

data class HomePreviewCard(
    val id: String,
    @param:StringRes val title: Int,
    @param:StringRes val description: Int,
    @param:StringRes val category: Int,
)

/** Deliberately bundled sample content, independent of the future SDK/LLM data sources. */
internal val HomePreviewCards = listOf(
    HomePreviewCard(
        "coast-coffee",
        R.string.home_card_coffee_title,
        R.string.home_card_coffee_body,
        R.string.home_category_rest,
    ),
    HomePreviewCard(
        "coast-walk",
        R.string.home_card_walk_title,
        R.string.home_card_walk_body,
        R.string.home_category_walk,
    ),
    HomePreviewCard(
        "coast-view",
        R.string.home_card_view_title,
        R.string.home_card_view_body,
        R.string.home_category_view,
    ),
)
