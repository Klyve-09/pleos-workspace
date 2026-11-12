package dev.klyves.pleos.gildongi.data.place.tour

import android.content.Context
import dev.klyves.pleos.gildongi.agent.contract.RecommendationProviderError
import dev.klyves.pleos.gildongi.agent.contract.TourContentType
import dev.klyves.pleos.gildongi.agent.contract.TourPlace
import dev.klyves.pleos.gildongi.agent.contract.TourPlaceDetails
import dev.klyves.pleos.gildongi.data.config.loadRecommendationSettings
import dev.klyves.pleos.gildongi.data.config.recommendationKey
import dev.klyves.pleos.gildongi.data.network.RecommendationHttp
import java.io.IOException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.HttpUrl
import org.json.JSONException
import org.json.JSONObject

internal const val TOUR_API_PROVIDER = "tour_api"

internal class TourApi(
    private val http: RecommendationHttp = RecommendationHttp(),
    private val keyProvider: suspend () -> String? = { null },
) {
    suspend fun loadKey(): String? = keyProvider()

    suspend fun rows(
        operation: String,
        key: String,
        vararg arguments: Pair<String, String>,
        limit: Int = 10,
    ): List<JSONObject> {
        val url = HttpUrl.get("https://apis.data.go.kr/B551011/KorService2")
            .newBuilder().addPathSegment(operation).addQueryParameter("serviceKey", key)
            .addQueryParameter("MobileOS", "AND").addQueryParameter("MobileApp", "GildongiApp")
            .addQueryParameter("_type", "json").addQueryParameter("numOfRows", limit.toString())
            .addQueryParameter("pageNo", "1")
        arguments.forEach { (name, value) -> url.addQueryParameter(name, value) }
        val response = try {
            http.tourJson(url.build()).optJSONObject("response")
        } catch (_: IOException) {
            throw RecommendationProviderError(TOUR_API_PROVIDER)
        } catch (_: JSONException) {
            throw RecommendationProviderError(TOUR_API_PROVIDER)
        }
        val code = response?.optJSONObject("header")?.optString("resultCode")?.toIntOrNull()
        if (code != 0) {
            throw RecommendationProviderError(
                TOUR_API_PROVIDER,
                if (code in setOf(20, 30, 31, 32)) 401 else null,
            )
        }
        val items = response.optJSONObject("body")?.optJSONObject("items")?.optJSONArray("item")
            ?: return emptyList()
        return (0 until minOf(items.length(), limit)).mapNotNull(items::optJSONObject)
    }

    suspend fun details(place: TourPlace): TourPlaceDetails? = withTimeoutOrNull(3_000L) {
        val key = loadKey() ?: return@withTimeoutOrNull null
        coroutineScope {
            val intro = if (place.type == TourContentType.LODGING) {
                async { detailRow("detailIntro2", key, place, "contentTypeId" to place.type.id) }
            } else {
                null
            }
            val common = detailRow("detailCommon2", key, place)
            val lodging = intro?.await()
            TourPlaceDetails(
                common?.tourText("overview", 240),
                lodging?.tourText("checkintime", 50),
                lodging?.tourText("checkouttime", 50),
            )
        }
    }

    private suspend fun detailRow(
        operation: String,
        key: String,
        place: TourPlace,
        vararg arguments: Pair<String, String>,
    ): JSONObject? = try {
        rows(operation, key, "contentId" to place.contentId, *arguments, limit = 1)
            .singleOrNull { row ->
                row.optString("contentid") == place.contentId &&
                    row.optString("contenttypeid") == place.type.id
            }
    } catch (_: RecommendationProviderError) {
        null
    }

    companion object {
        fun create(context: Context, http: RecommendationHttp = RecommendationHttp()): TourApi =
            TourApi(http) { loadRecommendationSettings(context)?.recommendationKey("TOUR_API_KEY") }
    }
}
