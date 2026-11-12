package dev.klyves.pleos.gildongi.agent.contract

import android.location.Location
import java.io.IOException

internal enum class PlaceRequest(val commute: Boolean = false) {
    CONTEXTUAL,
    ATTRACTION,
    EVENT,
    LODGING,
    RESTAURANT,
    CAFE,
    PARKING(commute = true),
    CONVENIENCE(commute = true),
    SHORT_BREAK,
}

internal data class PlacePoint(val latitude: Double, val longitude: Double) {
    val isValid: Boolean get() = latitude in -90.0..90.0 && longitude in -180.0..180.0
    val isMappable: Boolean get() = isValid && (latitude != 0.0 || longitude != 0.0)

    fun distanceTo(other: PlacePoint): Float = if (this == other) {
        0f
    } else {
        FloatArray(1).also {
            Location.distanceBetween(latitude, longitude, other.latitude, other.longitude, it)
        }[0]
    }
}

internal data class RecommendationPlace(
    val id: String,
    val name: String,
    val address: String,
    val point: PlacePoint,
    val approach: PlacePoint,
    val providerId: String?,
    val tour: TourPlace? = null,
) {
    val isMappable: Boolean get() = providerId != null && point.isMappable && approach.isMappable
}

internal data class RoadEstimate(val meters: Int, val seconds: Int)

internal data class VerifiedPlace(
    val place: RecommendationPlace,
    val road: RoadEstimate,
    val detour: RoadEstimate?,
    val category: PlaceRequest,
    val matchesContext: Boolean = false,
)

internal interface RecommendationPlaces {
    suspend fun search(query: GildongiPlaceQuery): List<RecommendationPlace>

    suspend fun route(query: GildongiRouteQuery): RoadEstimate?
}

internal enum class RecommendationStatus {
    IDLE,
    SEARCHING,
    NEEDS_LOCATION,
    NEEDS_ROUTE,
    NEEDS_MAP,
    NEEDS_KEY,
    NO_PLACE,
    DEFERRED,
    UNAVAILABLE,
    EXPIRED,
    SELECTED,
}

internal data class RecommendationResult(
    val status: RecommendationStatus,
    val selected: VerifiedPlace? = null,
    val lookedUpAt: Long = 0L,
)

internal class RecommendationProviderError(val provider: String, val code: Int? = null) :
    IOException()
