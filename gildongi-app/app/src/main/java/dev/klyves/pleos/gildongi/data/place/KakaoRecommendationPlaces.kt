package dev.klyves.pleos.gildongi.data.place

import com.kakaomobility.knsdk.KNCarFuel
import com.kakaomobility.knsdk.KNRoutePriority
import com.kakaomobility.knsdk.KNSDK
import com.kakaomobility.knsdk.KNSearchReqType
import com.kakaomobility.knsdk.common.objects.KNPOI
import com.kakaomobility.knsdk.common.util.IntPoint
import com.kakaomobility.knsdk.common.util.MBR
import com.kakaomobility.knsdk.trip.kntrip.KNTrip
import com.kakaomobility.knsdk.trip.kntrip.knroute.KNRoute
import dev.klyves.pleos.gildongi.agent.contract.GildongiPlaceQuery
import dev.klyves.pleos.gildongi.agent.contract.GildongiRouteQuery
import dev.klyves.pleos.gildongi.agent.contract.PlacePoint
import dev.klyves.pleos.gildongi.agent.contract.PlaceRequest
import dev.klyves.pleos.gildongi.agent.contract.RecommendationPlace
import dev.klyves.pleos.gildongi.agent.contract.RecommendationPlaces
import dev.klyves.pleos.gildongi.agent.contract.RecommendationProviderError
import dev.klyves.pleos.gildongi.agent.contract.RoadEstimate
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import timber.log.Timber

/** Queries through the existing initialized Kakao SDK. Route estimates own independent KNTrips. */
internal class KakaoRecommendationPlaces : RecommendationPlaces {
    override suspend fun search(query: GildongiPlaceQuery): List<RecommendationPlace> {
        val kind = query.kind
        val center = query.center
        val category = when (kind) {
            PlaceRequest.PARKING -> 20
            PlaceRequest.RESTAURANT -> 30
            PlaceRequest.CONVENIENCE -> 72
            else -> null
        }
        if (category != null) {
            return searchAround(
                category,
                center,
                query.radiusMeters,
            )
        }
        return if (query.keyword.isBlank()) emptyList() else searchKeyword(query.keyword, center)
    }

    private suspend fun searchAround(
        category: Int,
        center: PlacePoint,
        radius: Int,
    ): List<RecommendationPlace> {
        val point = KNSDK.convertWGS84ToKATEC(center.longitude, center.latitude)
        val x = point.x.roundToInt()
        val y = point.y.roundToInt()
        val bounds = MBR(
            IntPoint(x - radius, y - radius),
            IntPoint(x + radius, y + radius),
        )
        val pois = suspendCancellableCoroutine { continuation ->
            // This category query covers non-fuel POIs and still requires a fuel argument.
            KNSDK.reqPoiSearchAround(category, KNCarFuel.KNCarFuel_Electric, point, bounds) {
                    error,
                    result,
                ->
                if (error != null || result == null) {
                    continuation.resumeWithException(RecommendationProviderError("kakao_lookup"))
                } else {
                    continuation.resume(result.poiList.orEmpty())
                }
            }
        }
        Timber.tag("GildongiRecommendation").i("kakaoResults=%d", pois.size)
        return pois.take(10).mapNotNull { poi ->
            val id = poi.poiId.trim().takeUnless(String::isBlank)?.let { "kakao:$it" }
                ?: return@mapNotNull null
            val name = poi.name.trim().take(120)
            val location = IntPoint(poi.x, poi.y).toWgs84()
            if (name.isBlank() || !location.isValid) return@mapNotNull null
            val approach = poi.guideList.orEmpty().firstNotNullOfOrNull { guide ->
                IntPoint(guide.x, guide.y).toWgs84().takeIf {
                    it.isValid && location.distanceTo(it) <= 120
                }
            } ?: location
            val address = poi.rnaddr.orEmpty().ifBlank { poi.addr.orEmpty() }.trim().take(160)
            RecommendationPlace(id, name, address, location, approach, id)
        }
    }

    internal suspend fun searchKeyword(
        keyword: String,
        center: PlacePoint,
    ): List<RecommendationPlace> {
        val point = center.toKatec()
        val pois = suspendCancellableCoroutine { continuation ->
            KNSDK.reqSearch(
                keyword,
                1,
                10,
                KNSearchReqType.KNSearchReqType_3,
                point.x,
                point.y,
            ) {
                    error,
                    result,
                ->
                if (error != null || result == null) {
                    continuation.resumeWithException(RecommendationProviderError("kakao_lookup"))
                } else {
                    continuation.resume(result.placeResult?.poiList.orEmpty())
                }
            }
        }
        Timber.tag("GildongiRecommendation").i("kakaoResults=%d", pois.size)
        return pois.take(10).mapNotNull { poi ->
            val name = poi.name.trim().take(120)
            val address = poi.rnAddress.orEmpty().ifBlank { poi.address.orEmpty() }.trim().take(160)
            val location = poi.pos.toWgs84()
            if (name.isBlank() || !location.isValid) return@mapNotNull null
            val guide = poi.guidePoints.orEmpty().firstOrNull { point ->
                val approach = point.pos.toWgs84()
                approach.isValid && location.distanceTo(approach) <= 120
            }
            // The keyword API can omit place IDs even when the point and address are present.
            // The fallback only deduplicates cards and is never used as a map or destination ID.
            val providerId = guide?.poiId?.trim()?.takeUnless(String::isBlank)?.let { "kakao:$it" }
            val id = providerId ?: "$name|$address|${poi.pos.x},${poi.pos.y}"
            RecommendationPlace(
                id,
                name,
                address,
                location,
                guide?.pos?.toWgs84() ?: location,
                providerId,
            )
        }
    }

    override suspend fun route(query: GildongiRouteQuery): RoadEstimate? {
        val origin = query.origin
        val destination = query.destination
        val via = query.via
        val waypoint = via?.toPoi("Waypoint")
        val goal = destination.toPoi("Destination")
        val trip = suspendCancellableCoroutine<KNTrip?> { continuation ->
            KNSDK.makeTripWithStart(
                origin.toPoi("Origin"),
                goal,
                waypoint?.let { mutableListOf(it) },
                "pleos",
            ) { error, value ->
                continuation.resume(value.takeIf { error == null })
            }
        } ?: return null
        val route = suspendCancellableCoroutine<KNRoute?> { continuation ->
            trip.routeWithPriority(KNRoutePriority.KNRoutePriority_Recommand, 0) { error, routes ->
                continuation.resume(routes?.firstOrNull().takeIf { error == null })
            }
        } ?: return null
        if (route.totalDist <= 0 || route.totalTime <= 0 || route.containsFerryRoute) return null
        if (via != null && waypoint != null) {
            val matched = route.locationOfPoi(waypoint)?.pos ?: return null
            val point = IntPoint(matched.x.roundToInt(), matched.y.roundToInt()).toWgs84()
            if (!point.isValid ||
                point.distanceTo(via) > query.validation.endpointToleranceMeters
            ) {
                return null
            }
        } else if (route.totalDist <= query.validation.directEndpointCheckMeters) {
            // The SDK reports a matched point for intermediate stops. For a short direct
            // route, use the end of its WGS84 road geometry to check the destination.
            val endpoint =
                withContext(Dispatchers.Default) { route.routePolylineWGS84()?.lastOrNull() }
                    ?: return null
            val longitude = endpoint["x"]?.toDouble() ?: return null
            val latitude = endpoint["y"]?.toDouble() ?: return null
            val point = PlacePoint(latitude, longitude)
            if (!point.isValid ||
                point.distanceTo(destination) > query.validation.endpointToleranceMeters
            ) {
                return null
            }
        }
        return RoadEstimate(route.totalDist, route.totalTime)
    }

    private fun PlacePoint.toKatec(): IntPoint =
        KNSDK.convertWGS84ToKATEC(longitude, latitude).let {
            IntPoint(it.x.roundToInt(), it.y.roundToInt())
        }

    private fun PlacePoint.toPoi(name: String): KNPOI = toKatec().let { KNPOI(name, it.x, it.y) }

    private fun IntPoint.toWgs84(): PlacePoint =
        KNSDK.convertKATECToWGS84(x, y).let { PlacePoint(it.y, it.x) }
}
