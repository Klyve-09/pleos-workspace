package dev.klyves.pleos.gildongi.output.speech

import dev.klyves.pleos.gildongi.agent.contract.RecommendationStatus
import dev.klyves.pleos.gildongi.agent.contract.VerifiedPlace

internal data class RecommendationVoiceReply(
    val status: RecommendationStatus,
    val place: VerifiedPlace?,
    val automatic: Boolean = false,
    val isCurrent: () -> Boolean,
)
