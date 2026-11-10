package dev.klyves.pleos.gildongi.recommendation.photos

import android.content.Context
import dev.klyves.pleos.gildongi.recommendation.PlacePoint
import dev.klyves.pleos.gildongi.recommendation.RecommendationHttp
import dev.klyves.pleos.gildongi.recommendation.RecommendationPlace
import dev.klyves.pleos.gildongi.recommendation.tour.TourApi
import java.io.IOException
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.HttpUrl
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

internal enum class PhotoSource { WIKIMEDIA, TOUR_API }

internal data class PlacePhoto(
    val placeKey: String,
    val id: String,
    val url: String,
    val sourceUrl: String,
    val authorHtml: String,
    val license: String,
    val licenseUrl: String,
    val source: PhotoSource = PhotoSource.WIKIMEDIA,
)

/** Resolves actual provider photos; identity, rights and download validity are checked separately. */
internal class PlacePhotoProvider(
    private val http: RecommendationHttp = RecommendationHttp(),
    tour: TourApi = TourApi(http),
) {
    private val tourPhotos = TourPlacePhotos(tour)

    suspend fun find(place: RecommendationPlace): PlacePhoto? {
        if (!place.point.isMappable || place.name.isBlank()) return null
        val tour = withTimeoutOrNull(3_000) {
            try {
                tourPhotos.find(place)
            } catch (_: IOException) {
                null
            } catch (_: JSONException) {
                null
            }
        }
        return tour ?: wikimedia(place)
    }

    private suspend fun wikimedia(place: RecommendationPlace): PlacePhoto? =
        withTimeoutOrNull(3_000) {
            if (!place.point.isMappable || place.name.isBlank()) return@withTimeoutOrNull null
            try {
                val lookup = HttpUrl.get("https://ko.wikipedia.org/w/api.php").newBuilder()
                    .addQueryParameter("action", "query")
                    .addQueryParameter("generator", "search")
                    .addQueryParameter("gsrsearch", "\"${place.name.replace("\"", "")}\"")
                    .addQueryParameter("gsrlimit", "5")
                    .addQueryParameter("prop", "coordinates|pageimages")
                    .addQueryParameter("piprop", "name")
                    .addQueryParameter("format", "json")
                    .addQueryParameter("formatversion", "2").build()
                val pages = http.json(lookup).optJSONObject("query")?.optJSONArray("pages")
                    ?: return@withTimeoutOrNull null
                val article = matchingArticle(place, pages) ?: return@withTimeoutOrNull null
                val file = article.optString("pageimage").takeIf(String::isNotBlank)
                    ?: return@withTimeoutOrNull null
                val metadata = HttpUrl.get("https://commons.wikimedia.org/w/api.php").newBuilder()
                    .addQueryParameter("action", "query")
                    .addQueryParameter("titles", "File:$file")
                    .addQueryParameter("prop", "imageinfo")
                    .addQueryParameter("iiprop", "url|extmetadata")
                    .addQueryParameter("iiextmetadatafilter", "Artist|LicenseShortName|LicenseUrl")
                    .addQueryParameter("iiurlwidth", "960")
                    .addQueryParameter("format", "json")
                    .addQueryParameter("formatversion", "2").build()
                val image = http.json(metadata).optJSONObject("query")?.optJSONArray("pages")
                    ?.optJSONObject(0)?.optJSONArray("imageinfo")?.optJSONObject(0)
                    ?: return@withTimeoutOrNull null
                parsePhoto(place.id, file, image)
            } catch (_: IOException) {
                null
            } catch (_: JSONException) {
                null
            }
        }

    companion object {
        fun create(context: Context): PlacePhotoProvider {
            val http = RecommendationHttp()
            return PlacePhotoProvider(http, TourApi.create(context.applicationContext, http))
        }

        internal fun matchingArticle(place: RecommendationPlace, pages: JSONArray): JSONObject? =
            (0 until pages.length()).mapNotNull { pages.optJSONObject(it) }.filter { page ->
                val coordinates = page.optJSONArray("coordinates")?.optJSONObject(0)
                    ?: return@filter false
                val point = PlacePoint(coordinates.optDouble("lat"), coordinates.optDouble("lon"))
                photoNamesMatch(place, page.optString("title")) &&
                    coordinates.optString("globe") == "earth" &&
                    point.isMappable &&
                    place.point.distanceTo(point) <= 100f
            }.singleOrNull()

        internal fun parsePhoto(placeKey: String, file: String, image: JSONObject): PlacePhoto? {
            val extra = image.optJSONObject("extmetadata") ?: return null
            fun field(name: String) = extra.optJSONObject(name)?.optString("value").orEmpty()
            val license = field("LicenseShortName")
            if (license !in setOf("CC BY 4.0", "CC BY-SA 4.0", "CC0")) return null
            val licenseUrl = HttpUrl.parse(field("LicenseUrl")) ?: return null
            if (!RecommendationHttp.allowed(licenseUrl, setOf("creativecommons.org"))) return null
            val source = HttpUrl.parse(image.optString("descriptionurl")) ?: return null
            if (!RecommendationHttp.allowed(source, setOf("commons.wikimedia.org"))) return null
            val url = image.optString("thumburl").ifBlank { image.optString("url") }
            val parsed = HttpUrl.parse(url) ?: return null
            if (!RecommendationHttp.allowed(
                    parsed,
                    setOf("upload.wikimedia.org", "thumb.wikimedia.org"),
                )
            ) {
                return null
            }
            val author = field("Artist").takeIf { it.isNotBlank() && it.length <= 4_096 }
                ?: return null
            return PlacePhoto(
                placeKey,
                file,
                url,
                source.toString(),
                author,
                license,
                licenseUrl.toString(),
            )
        }
    }
}
