package dev.klyves.pleos.gildongi.recommendation

import androidx.lifecycle.ViewModel
import dev.klyves.pleos.gildongi.journey.TripSnapshot
import dev.klyves.pleos.kakaonavi.NavigationDestination

internal sealed interface RecommendationCard {
    data class Place(val place: VerifiedPlace, val category: PlaceRequest) : RecommendationCard
    data class Summary(
        val destination: String,
        val remainingMeters: Int,
        val remainingSeconds: Int,
        val rangeMeters: Float?,
    ) : RecommendationCard
    data class Checklist(val names: List<String>) : RecommendationCard
}

internal enum class RecommendationAction(val tag: String) {
    SAVE("recommendation-save"),
    NEXT("recommendation-next"),
    READ("recommendation-read"),
    SHOW_ON_MAP("recommendation-show-on-map"),
    SELECT("recommendation-select"),
}

internal data class CardSession(
    val journey: String,
    val revision: Long,
    val collection: Long,
    val route: Long?,
) {
    companion object {
        fun from(trip: TripSnapshot): CardSession? = trip.journey.id?.takeIf {
            trip.collecting && trip.journey.context != null
        }?.let {
            CardSession(it, trip.journey.revision, trip.session, trip.navigation.routeRevision)
        }
    }
}

internal data class RecommendationCardEntry(
    val id: Long,
    val session: CardSession,
    val card: RecommendationCard,
    val expiresAt: Long,
    val origin: PlacePoint? = null,
    val destination: PlacePoint? = null,
)

internal data class RecommendationOutput(
    val status: RecommendationStatus = RecommendationStatus.IDLE,
    val current: RecommendationCardEntry? = null,
    val position: Int = 0,
    val count: Int = 0,
    val saved: Boolean = false,
    val selected: Boolean = false,
    val canShowOnMap: Boolean = false,
    val canConfirmDestination: Boolean = false,
    val confirmation: DestinationConfirmation? = null,
    val hasChecklist: Boolean = false,
    val hasSummary: Boolean = false,
    val canRead: Boolean = false,
    val actionRevision: Long = 0,
)

internal data class DestinationConfirmation(
    val id: Long,
    val entry: RecommendationCardEntry,
    val destination: NavigationDestination,
    val address: String,
    val previousDestination: NavigationDestination?,
    val routeRevision: Long,
    val mapGeneration: Int,
    val journeyGeneration: Long,
)

internal class RecommendationMemory : ViewModel() {
    data class SavedPlace(val id: String, val name: String, val savedAt: Long)

    val saved = linkedMapOf<String, SavedPlace>()
    var cardsForRecreation: List<RecommendationCardEntry> = emptyList()
    var currentId: Long? = null
    var sequence = 0L

    fun save(place: RecommendationPlace, now: Long) {
        if (place.id in saved) return
        if (saved.size >= 20) saved.remove(saved.keys.first())
        saved[place.id] = SavedPlace(place.id, place.name, now)
    }
}
