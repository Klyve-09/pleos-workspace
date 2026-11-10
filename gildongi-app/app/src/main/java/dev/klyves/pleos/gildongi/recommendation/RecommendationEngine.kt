package dev.klyves.pleos.gildongi.recommendation

import android.location.Location
import androidx.annotation.StringRes
import dev.klyves.pleos.gildongi.R
import dev.klyves.pleos.gildongi.recommendation.tour.TourPlace
import java.io.IOException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeoutOrNull
import timber.log.Timber

internal enum class PlaceRequest(
    val keyword: String,
    @param:StringRes val label: Int,
    val commute: Boolean = false,
) {
    CONTEXTUAL("", R.string.recommendation_contextual),
    ATTRACTION("관광명소", R.string.recommendation_attraction),
    EVENT("", R.string.recommendation_event),
    LODGING("", R.string.recommendation_lodging),
    RESTAURANT("음식점", R.string.recommendation_restaurant),
    CAFE("카페", R.string.recommendation_cafe),
    PARKING("주차장", R.string.recommendation_parking, commute = true),
    CONVENIENCE("편의점", R.string.recommendation_convenience, commute = true),
    SHORT_BREAK("", R.string.recommendation_break),
}

internal data class PlacePoint(val latitude: Double, val longitude: Double) {
    val isValid: Boolean get() = latitude in -90.0..90.0 && longitude in -180.0..180.0
    val isMappable: Boolean get() = isValid && (latitude != 0.0 || longitude != 0.0)

    fun distanceTo(other: PlacePoint): Float = FloatArray(1).also {
        Location.distanceBetween(latitude, longitude, other.latitude, other.longitude, it)
    }[0]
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

internal const val MAX_TRAVEL_ROAD_METERS = 4_000
internal const val TRAVEL_SEARCH_RADIUS_METERS = 3_000
private const val MAX_ROUTE_CANDIDATES = 3

internal data class RoadEstimate(val meters: Int, val seconds: Int)

internal data class VerifiedPlace(
    val place: RecommendationPlace,
    val road: RoadEstimate,
    val detour: RoadEstimate?,
    val category: PlaceRequest,
    val matchesContext: Boolean = false,
)

internal interface RecommendationPlaces {
    suspend fun search(kind: PlaceRequest, center: PlacePoint): List<RecommendationPlace>

    suspend fun route(
        origin: PlacePoint,
        destination: PlacePoint,
        via: PlacePoint? = null,
    ): RoadEstimate?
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

internal class RecommendationEngine(
    private val places: RecommendationPlaces,
    private val choose: suspend (PlaceRequest, List<VerifiedPlace>) -> String?,
    private val chooseLookup: suspend () -> PlaceRequest?,
    private val elapsed: () -> Long,
) {
    private data class SearchResults(
        val category: PlaceRequest,
        val places: List<RecommendationPlace>,
    )

    private data class NearbyPlace(
        val place: RecommendationPlace,
        val category: PlaceRequest,
        val distance: Float,
    )

    suspend fun recommend(
        request: PlaceRequest,
        origin: PlacePoint,
        destination: PlacePoint?,
        plan: JourneyRecommendationPlan? = null,
    ): RecommendationResult =
        withTimeoutOrNull(if (request == PlaceRequest.SHORT_BREAK) 10_000L else 8_000L) {
            val kind = if (request == PlaceRequest.SHORT_BREAK) {
                val modelStart = elapsed()
                val lookup = chooseLookup()
                Timber.tag("GildongiRecommendation").i("claudeMs=%d", elapsed() - modelStart)
                lookup
                    ?: return@withTimeoutOrNull RecommendationResult(RecommendationStatus.DEFERRED)
            } else {
                request
            }
            val center = destination ?: origin
            val started = elapsed()
            val results = if (kind == PlaceRequest.CONTEXTUAL) {
                searchTogether(plan?.categories.orEmpty(), center)
            } else {
                listOf(SearchResults(kind, places.search(kind, center)))
            }
            val radius = if (destination == null) TRAVEL_SEARCH_RADIUS_METERS else 500
            val nearby = shortlist(results, center, radius)
            val lookedUpAt = elapsed()
            Timber.tag(
                "GildongiRecommendation",
            ).i(
                "lookupMs=%d shortlist=%d categories=%s",
                lookedUpAt - started,
                nearby.size,
                results.joinToString { "${it.category}=${it.places.size}" },
            )
            if (nearby.isEmpty()) {
                return@withTimeoutOrNull RecommendationResult(RecommendationStatus.NO_PLACE)
            }

            val verified = mutableListOf<VerifiedPlace>()
            val preferred = plan?.preferred.orEmpty()
            val finished = withTimeoutOrNull(4_500L) {
                val direct = destination?.let {
                    places.route(origin, it) ?: return@withTimeoutOrNull false
                }
                for ((place, category) in nearby) {
                    val road = places.route(
                        origin,
                        destination ?: place.approach,
                        if (direct == null) null else place.approach,
                    ) ?: continue
                    val detour = direct?.let {
                        RoadEstimate(
                            (road.meters - it.meters).coerceAtLeast(0),
                            (road.seconds - it.seconds).coerceAtLeast(0),
                        )
                    }
                    val allowed = if (detour == null) {
                        road.meters <= MAX_TRAVEL_ROAD_METERS && road.seconds <= 600
                    } else {
                        detour.meters <= 500 && detour.seconds <= 120
                    }
                    if (allowed) {
                        verified.add(
                            VerifiedPlace(place, road, detour, category, category in preferred),
                        )
                    }
                }
                true
            }
            Timber.tag("GildongiRecommendation").i(
                "routeMs=%d verified=%d",
                elapsed() - lookedUpAt,
                verified.size,
            )
            if (verified.isEmpty()) {
                val status = when (finished) {
                    true -> RecommendationStatus.NO_PLACE
                    false -> RecommendationStatus.DEFERRED
                    null -> RecommendationStatus.UNAVAILABLE
                }
                return@withTimeoutOrNull RecommendationResult(status)
            }
            verified.sortWith(
                compareBy(
                    { !it.matchesContext },
                    { it.place.tour?.event?.daysUntilStart ?: 0 },
                    { it.detour?.seconds ?: it.road.seconds },
                    { it.detour?.meters ?: it.road.meters },
                ),
            )

            val modelStart = elapsed()
            val choice = choose(kind, verified)
            Timber.tag("GildongiRecommendation").i("jevMs=%d", elapsed() - modelStart)
            if (choice ==
                "none"
            ) {
                return@withTimeoutOrNull RecommendationResult(RecommendationStatus.NO_PLACE)
            }
            val selected = verified.indices.firstOrNull { "p$it" == choice }?.let(verified::get)
            if (selected ==
                null
            ) {
                return@withTimeoutOrNull RecommendationResult(RecommendationStatus.DEFERRED)
            }
            RecommendationResult(RecommendationStatus.SELECTED, selected, lookedUpAt)
        } ?: RecommendationResult(RecommendationStatus.UNAVAILABLE)

    private suspend fun searchTogether(
        categories: List<PlaceRequest>,
        center: PlacePoint,
    ): List<SearchResults> = coroutineScope {
        val lookups = categories.map { category ->
            async {
                try {
                    val candidates = withTimeoutOrNull(3_250L) { places.search(category, center) }
                        ?: throw RecommendationProviderError("contextual_lookup")
                    Result.success(SearchResults(category, candidates))
                } catch (error: RecommendationProviderError) {
                    Result.failure(error)
                }
            }
        }.awaitAll()
        val successful = lookups.mapNotNull { it.getOrNull() }
        if (successful.all { it.places.isEmpty() }) {
            lookups.firstOrNull { it.isFailure }?.getOrThrow()
        }
        successful
    }

    private fun shortlist(
        results: List<SearchResults>,
        center: PlacePoint,
        radius: Int,
    ): List<NearbyPlace> = results.flatMap { (category, places) ->
        places.distinctBy { it.id }
            .map { NearbyPlace(it, category, center.distanceTo(it.point)) }
            .filter { it.distance <= radius }
            .sortedWith(compareBy({ it.place.tour?.event?.daysUntilStart ?: 0 }, { it.distance }))
            .take(MAX_ROUTE_CANDIDATES)
            .mapIndexed { index, place -> index to place }
    }
        // Reserve the first route checks for the best candidate from each available category.
        .sortedBy { it.first }
        .map { it.second }
        .distinctBy { it.place.id }
        .take(MAX_ROUTE_CANDIDATES)
}

internal class RecommendationProviderError(val provider: String, val code: Int? = null) :
    IOException()
