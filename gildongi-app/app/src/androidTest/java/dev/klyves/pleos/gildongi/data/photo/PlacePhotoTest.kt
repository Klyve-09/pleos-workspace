package dev.klyves.pleos.gildongi.data.photo

import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.klyves.pleos.gildongi.agent.contract.PhotoSource
import dev.klyves.pleos.gildongi.agent.contract.PlacePoint
import dev.klyves.pleos.gildongi.agent.contract.RecommendationPlace
import dev.klyves.pleos.gildongi.data.network.RecommendationHttp
import java.io.IOException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.Call
import okhttp3.HttpUrl
import okhttp3.MediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody
import okio.Buffer
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PlacePhotoTest {
    private val point = PlacePoint(35.991074, 126.711234)
    private val place = RecommendationPlace("test", "옛군산세관", "군산시 해망로 244-7", point, point, null)

    @Test
    fun nearbyNamesakesMissingCoordinatesAndAmbiguousMatchesDoNotGetPhotos() {
        val correct = article("구 군산세관 본관", 35.99138889, 126.71138889)
        val otherCity = article("구 군산세관 본관", 37.5, 127.0)
        val differentName = article("군산근대역사박물관", 35.991074, 126.711234)
        assertNotNull(PlacePhotoProvider.matchingArticle(place, JSONArray().put(correct)))
        assertNull(PlacePhotoProvider.matchingArticle(place, JSONArray().put(otherCity)))
        assertNull(PlacePhotoProvider.matchingArticle(place, JSONArray().put(differentName)))
        assertNull(PlacePhotoProvider.matchingArticle(place, JSONArray().put(correct).put(correct)))
        assertNull(
            PlacePhotoProvider.matchingArticle(
                place,
                JSONArray().put(
                    JSONObject().put("title", "옛군산세관"),
                ),
            ),
        )
    }

    @Test
    fun unknownLicenseAndUntrustedImageOrCreditUrlsAreRejected() {
        val metadata = JSONObject()
            .put("thumburl", "https://thumb.wikimedia.org/example.jpg")
            .put("descriptionurl", "https://commons.wikimedia.org/wiki/File:Example.jpg")
            .put(
                "extmetadata",
                JSONObject()
                    .put("Artist", JSONObject().put("value", "Example author"))
                    .put("LicenseShortName", JSONObject().put("value", "CC BY-SA 4.0"))
                    .put(
                        "LicenseUrl",
                        JSONObject().put("value", "https://creativecommons.org/licenses/by-sa/4.0"),
                    ),
            )
        assertNotNull(PlacePhotoProvider.parsePhoto(place.id, "Example.jpg", metadata))
        metadata.put("thumburl", "https://thumb.wikimedia.org.evil.invalid/example.jpg")
        assertNull(PlacePhotoProvider.parsePhoto(place.id, "Example.jpg", metadata))
        metadata.put("thumburl", "https://thumb.wikimedia.org/example.jpg")
        metadata.getJSONObject("extmetadata").getJSONObject("LicenseShortName")
            .put("value", "Unknown")
        assertNull(PlacePhotoProvider.parsePhoto(place.id, "Example.jpg", metadata))
    }

    @Test
    fun streamedImagesAreBoundedEvenWhenTheirLengthIsUnknown() = runBlocking {
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            assertNull(chain.request().header("Authorization"))
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(200)
                .message("OK").body(object : ResponseBody() {
                    override fun contentType() = MediaType.get("image/jpeg")
                    override fun contentLength() = -1L
                    override fun source() = Buffer().write(ByteArray(2 * 1024 * 1024 + 1))
                }).build()
        }.build()
        try {
            RecommendationHttp(client).image("https://thumb.wikimedia.org/oversized.jpg")
            throw AssertionError("An oversized stream was accepted")
        } catch (_: IOException) {
            // The body was bounded without relying on Content-Length.
        }
    }

    @Test
    fun redirectsAreValidatedBeforeAnotherRequestIsSent() = runBlocking {
        var calls = 0
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            calls++
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(302)
                .message("Found").header("Location", "http://127.0.0.1/private")
                .body(ResponseBody.create(null, ByteArray(0))).build()
        }.build()
        try {
            RecommendationHttp(client).image("https://thumb.wikimedia.org/redirect.jpg")
            throw AssertionError("An untrusted redirect was accepted")
        } catch (_: IOException) {
            assertEquals(1, calls)
        }
        assertFalse(
            RecommendationHttp.allowed(
                HttpUrl.get("https://user@thumb.wikimedia.org/x"),
                setOf("thumb.wikimedia.org"),
            ),
        )
    }

    @Test
    fun cancellationStopsTheUnderlyingHttpCall() = runBlocking {
        val started = CountDownLatch(1)
        var request: Call? = null
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            request = chain.call()
            started.countDown()
            while (!chain.call().isCanceled()) Thread.sleep(10)
            throw IOException("Cancelled")
        }.build()
        assertNull(
            withTimeoutOrNull(300) {
                RecommendationHttp(client).image("https://thumb.wikimedia.org/slow.jpg")
            },
        )
        assertTrue(started.await(1, TimeUnit.SECONDS))
        assertTrue(requireNotNull(request).isCanceled())
    }

    @Test
    fun tourPhotosRequireMatchingNameAddressCoordinatesAndAnAllowedLicense() {
        val row = JSONObject().put("title", "옛군산세관")
            .put("addr1", "전북특별자치도 군산시 해망로 244-7 (장미동)")
            .put("mapy", point.latitude).put("mapx", point.longitude).put("contentid", "123")
            .put("firstimage", "https://tong.visitkorea.or.kr/photo.jpg")
            .put("cpyrhtDivCd", "Type3")
        assertNotNull(TourPlacePhotos.matchingPlace(place, listOf(row)))
        val photo = TourPlacePhotos.photo(place.id, "123", row, "firstimage")
        assertNotNull(photo)
        assertEquals(PhotoSource.TOUR_API, requireNotNull(photo).source)
        row.put("addr1", "군산시 해망로 240")
        assertNull(TourPlacePhotos.matchingPlace(place, listOf(row)))
        row.put("cpyrhtDivCd", "Type2")
        assertNull(TourPlacePhotos.photo(place.id, "123", row, "firstimage"))
        row.put("cpyrhtDivCd", "Type1").put("firstimage", "http://tong.visitkorea.or.kr/photo.jpg")
        assertEquals(
            "https://tong.visitkorea.or.kr/photo.jpg",
            TourPlacePhotos.photo(place.id, "123", row, "firstimage")?.url,
        )
        row.put("firstimage", "http://tong.visitkorea.or.kr.evil.invalid/photo.jpg")
        assertNull(TourPlacePhotos.photo(place.id, "123", row, "firstimage"))
    }

    @Test
    fun regionalAliasesUseThePlaceAddressAndPreserveBranchNames() {
        val museum = place.copy(name = "근대역사박물관", address = "전북특별자치도 군산시 해망로 240")
        assertTrue(photoNamesMatch(museum, "군산근대역사박물관"))
        assertFalse(photoNamesMatch(museum, "서울근대역사박물관"))
        val cafe = place.copy(name = "카페(시청점)")
        assertFalse(photoNamesMatch(cafe, "카페(역전점)"))
    }

    private fun article(title: String, lat: Double, lon: Double) = JSONObject()
        .put("title", title).put(
            "coordinates",
            JSONArray().put(
                JSONObject()
                    .put("lat", lat).put("lon", lon).put("globe", "earth"),
            ),
        )
}
