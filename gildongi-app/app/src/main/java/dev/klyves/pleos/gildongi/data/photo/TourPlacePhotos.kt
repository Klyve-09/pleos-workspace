package dev.klyves.pleos.gildongi.data.photo

import dev.klyves.pleos.gildongi.agent.contract.PhotoSource
import dev.klyves.pleos.gildongi.agent.contract.PlacePhoto
import dev.klyves.pleos.gildongi.agent.contract.PlacePoint
import dev.klyves.pleos.gildongi.agent.contract.RecommendationPlace
import dev.klyves.pleos.gildongi.data.network.RecommendationHttp
import dev.klyves.pleos.gildongi.data.place.tour.TourApi
import dev.klyves.pleos.gildongi.data.place.tour.tourContentId
import dev.klyves.pleos.gildongi.data.place.tour.tourPoint
import okhttp3.HttpUrl
import org.json.JSONObject

internal class TourPlacePhotos(private val api: TourApi) {
    suspend fun find(place: RecommendationPlace): PlacePhoto? {
        val linked = place.tour
        linked?.photo?.let { return it }
        val key = api.loadKey() ?: return null
        val id = linked?.contentId ?: run {
            val rows = api.rows("searchKeyword2", key, "keyword" to place.name)
            val match = matchingPlace(place, rows) ?: return null
            val contentId = match.tourContentId() ?: return null
            photo(place.id, contentId, match, "firstimage")?.let { return it }
            contentId
        }
        return api.rows("detailImage2", key, "contentId" to id, "imageYN" to "Y")
            .filter { it.tourContentId() == id }
            .firstNotNullOfOrNull { photo(place.id, id, it, "originimgurl") }
    }

    companion object {
        private const val IMAGE_HOST = "tong.visitkorea.or.kr"
        private val IMAGE_HOSTS = setOf(IMAGE_HOST)
        private val roadNumber = Regex("([가-힣0-9·.]+(?:로|길))\\s*(\\d+(?:-\\d+)?)")

        private fun address(value: String): String {
            val clean = value.substringBefore('(')
            val road = roadNumber.find(clean)
            return road?.let { it.groupValues[1] + it.groupValues[2] }
                ?: clean.filter(Char::isLetterOrDigit)
        }

        internal fun matchingPlace(
            place: RecommendationPlace,
            rows: List<JSONObject>,
        ): JSONObject? = rows.filter { row ->
            row.tourContentId() != null &&
                matchesPlace(
                    place,
                    row.optString("title"),
                    row.optString("addr1"),
                    row.tourPoint(),
                )
        }.distinctBy { it.tourContentId() }.singleOrNull()

        internal fun matchesPlace(
            place: RecommendationPlace,
            name: String,
            providerAddress: String,
            point: PlacePoint,
        ): Boolean {
            val normalized = address(place.address)
            return normalized.isNotBlank() &&
                normalized == address(providerAddress) &&
                point.isMappable &&
                place.point.isMappable &&
                photoNamesMatch(place, name) &&
                place.point.distanceTo(point) <= 100f
        }

        internal fun photo(
            placeKey: String,
            id: String,
            row: JSONObject,
            field: String,
        ): PlacePhoto? {
            val type = row.optString("cpyrhtDivCd")
            if (type !in setOf("Type1", "Type3")) return null
            val parsed = HttpUrl.parse(row.optString(field)) ?: return null
            // The catalog still lists some KTO images with http. Use TLS for the
            // same host and file without fetching the cleartext URL.
            val url = if (parsed.scheme() == "http" &&
                parsed.host() == IMAGE_HOST &&
                parsed.port() == 80
            ) {
                parsed.newBuilder().scheme("https").port(443).build()
            } else {
                parsed
            }
            if (!RecommendationHttp.allowed(url, IMAGE_HOSTS)) return null
            val number = type.removePrefix("Type")
            return PlacePhoto(
                placeKey,
                "tour:$id:${url.encodedPath()}",
                url.toString(),
                "https://www.data.go.kr/data/15101578/openapi.do",
                "한국관광공사",
                "KOGL $number",
                "https://www.kogl.or.kr/info/licenseType$number.do",
                PhotoSource.TOUR_API,
            )
        }
    }
}
