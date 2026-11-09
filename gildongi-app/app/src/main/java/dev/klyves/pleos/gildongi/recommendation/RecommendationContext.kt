package dev.klyves.pleos.gildongi.recommendation

import dev.klyves.pleos.gildongi.journey.JourneyContext

/** Active journey context for the recommendation panel. No purpose or destination is inferred here. */
data class RecommendationContext(val situationText: String, val contextRevision: Long) {
    companion object {
        fun from(context: JourneyContext): RecommendationContext =
            RecommendationContext(context.situationText, context.revision)
    }
}
