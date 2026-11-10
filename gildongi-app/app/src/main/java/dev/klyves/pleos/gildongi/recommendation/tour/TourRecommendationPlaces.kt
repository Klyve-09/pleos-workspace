package dev.klyves.pleos.gildongi.recommendation.tour

import dev.klyves.pleos.gildongi.recommendation.PlacePoint
import dev.klyves.pleos.gildongi.recommendation.PlaceRequest
import dev.klyves.pleos.gildongi.recommendation.RecommendationPlace
import dev.klyves.pleos.gildongi.recommendation.RecommendationPlaces
import dev.klyves.pleos.gildongi.recommendation.RecommendationProviderError
import dev.klyves.pleos.gildongi.recommendation.TRAVEL_SEARCH_RADIUS_METERS
import dev.klyves.pleos.gildongi.recommendation.photos.TourPlacePhotos
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject

/** TourAPI supplies travel candidates. Kakao owns road verification for both providers. */
internal class TourRecommendationPlaces(
    private val kakao: RecommendationPlaces,
    private val api: TourApi,
    private val today: () -> LocalDate = { LocalDate.now(KOREA) },
) : RecommendationPlaces by kakao {
    override suspend fun search(kind: PlaceRequest, center: PlacePoint): List<RecommendationPlace> =
        when (kind) {
            PlaceRequest.ATTRACTION -> attractions(center)
            PlaceRequest.EVENT, PlaceRequest.LODGING -> tourism(kind, center)
            else -> kakao.search(kind, center)
        }

    private suspend fun attractions(center: PlacePoint): List<RecommendationPlace> =
        coroutineScope {
            val tourLookup = async {
                try {
                    tourism(PlaceRequest.ATTRACTION, center)
                } catch (_: RecommendationProviderError) {
                    emptyList()
                }
            }
            val local = try {
                kakao.search(PlaceRequest.ATTRACTION, center).distinctBy { it.id }
            } catch (error: RecommendationProviderError) {
                return@coroutineScope tourLookup.await().ifEmpty { throw error }
            }
            val remaining = tourLookup.await().distinctBy { it.id }.toMutableList()
            val merged = local.map { place ->
                val match = remaining.singleOrNull {
                    TourPlacePhotos.matchesPlace(place, it.name, it.address, it.point)
                }
                if (match == null) {
                    place
                } else {
                    remaining.remove(match)
                    val linked = if (place.providerId !=
                        null
                    ) {
                        place
                    } else {
                        match.copy(approach = place.approach)
                    }
                    linked.copy(
                        tour = match.tour?.let {
                            it.copy(photo = it.photo?.copy(placeKey = linked.id))
                        },
                    )
                }
            }
            merged + remaining
        }

    private suspend fun tourism(kind: PlaceRequest, center: PlacePoint): List<RecommendationPlace> =
        withTimeoutOrNull(3_000L) {
            val key = api.loadKey() ?: throw RecommendationProviderError(TOUR_API_PROVIDER, 401)
            when (kind) {
                PlaceRequest.EVENT -> events(key, center)
                PlaceRequest.LODGING -> nearby(key, center, TourContentType.LODGING).mapNotNull {
                    candidate(it, center, setOf(TourContentType.LODGING))
                }
                else -> ATTRACTION_TYPES.toList().lookupAll { nearby(key, center, it) }
                    .mapNotNull { candidate(it, center, ATTRACTION_TYPES) }
            }
        } ?: throw RecommendationProviderError(TOUR_API_PROVIDER)

    private suspend fun events(key: String, center: PlacePoint): List<RecommendationPlace> {
        // The date-aware festival endpoint takes districts rather than coordinates. Discover
        // nearby districts first, then recheck the actual event coordinates and date range.
        val districts = nearby(key, center, limit = 20).mapNotNull { row ->
            val region = row.optString("lDongRegnCd")
            val district = row.optString("lDongSignguCd")
            if (region.matches(REGION_CODE) &&
                district.matches(DISTRICT_CODE) &&
                row.tourPoint().isNearby(center)
            ) {
                listOf("lDongRegnCd" to region, "lDongSignguCd" to district)
            } else {
                null
            }
        }.distinct().take(3).ifEmpty { listOf(emptyList()) }
        val start = today()
        val end = start.plusDays(7)
        return districts.lookupAll { district ->
            api.rows(
                "searchFestival2",
                key,
                "eventStartDate" to start.format(DateTimeFormatter.BASIC_ISO_DATE),
                "eventEndDate" to end.format(DateTimeFormatter.BASIC_ISO_DATE),
                "arrange" to "C",
                *district.toTypedArray(),
                limit = 30,
            )
        }.mapNotNull { row ->
            val period = TourEventPeriod.from(row, start, end) ?: return@mapNotNull null
            candidate(row, center, setOf(TourContentType.EVENT), period)
        }
    }

    private suspend fun nearby(
        key: String,
        center: PlacePoint,
        type: TourContentType? = null,
        limit: Int = 10,
    ): List<JSONObject> {
        val filters = type?.let { arrayOf("contentTypeId" to it.id) } ?: emptyArray()
        return api.rows(
            "locationBasedList2",
            key,
            "mapX" to center.longitude.toString(),
            "mapY" to center.latitude.toString(),
            "radius" to TRAVEL_SEARCH_RADIUS_METERS.toString(),
            "arrange" to "E",
            *filters,
            limit = limit,
        )
    }

    private fun candidate(
        row: JSONObject,
        center: PlacePoint,
        types: Set<TourContentType>,
        event: TourEventPeriod? = null,
    ): RecommendationPlace? {
        val type = types.firstOrNull { it.id == row.optString("contenttypeid") } ?: return null
        val contentId = row.tourContentId() ?: return null
        val name = row.tourText("title", 120) ?: return null
        val point = row.tourPoint().takeIf { it.isNearby(center) } ?: return null
        val address = listOfNotNull(row.tourText("addr1", 120), row.tourText("addr2", 50))
            .joinToString(" ").take(160)
        val id = "tour:$contentId"
        val tour = TourPlace(
            contentId,
            type,
            row.tourText("tel", 60),
            event,
            TourPlacePhotos.photo(id, contentId, row, "firstimage"),
        )
        return RecommendationPlace(id, name, address, point, point, id, tour)
    }

    private fun PlacePoint.isNearby(center: PlacePoint): Boolean =
        isMappable && center.isMappable && center.distanceTo(this) <= TRAVEL_SEARCH_RADIUS_METERS

    private suspend fun <T> List<T>.lookupAll(
        lookup: suspend (T) -> List<JSONObject>,
    ): List<JSONObject> = coroutineScope {
        val results = map {
            async {
                try {
                    Result.success(lookup(it))
                } catch (error: RecommendationProviderError) {
                    Result.failure(error)
                }
            }
        }.awaitAll()
        val rows = results.flatMap { it.getOrDefault(emptyList()) }
        if (rows.isEmpty()) results.firstOrNull { it.isFailure }?.getOrThrow()
        rows
    }

    private companion object {
        val ATTRACTION_TYPES =
            setOf(TourContentType.ATTRACTION, TourContentType.CULTURE, TourContentType.LEISURE)
        val KOREA: ZoneId = ZoneId.of("Asia/Seoul")
        val REGION_CODE = Regex("[0-9]{2}")
        val DISTRICT_CODE = Regex("[0-9]{3}")
    }
}
