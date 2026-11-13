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

// 범위: Android JSON·거리 계산과 실제 사진 파서/HTTP 래퍼를 검증한다.
// HTTP 응답은 가로채므로 공급자 실호출·TLS·이미지 디코딩은 검증하지 않는다.
@RunWith(AndroidJUnit4::class)
class PlacePhotoTest {
    private val point = PlacePoint(35.991074, 126.711234)
    private val place = RecommendationPlace("test", "옛군산세관", "군산시 해망로 244-7", point, point, null)

    // 검증: 위키 문서의 이름·좌표가 맞는 단일 후보만 허용하고, 다른 도시/이름·중복 문서·좌표 누락은 거절한다.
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

    // 검증: 허용 사진 메타데이터를 수락하고, 위장 이미지/출처/이용 조건 호스트·HTTP 출처와 알 수 없는 라이선스를 거절한다.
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
        metadata.put(
            "descriptionurl",
            "https://commons.wikimedia.org.evil.invalid/File:Example.jpg",
        )
        assertNull(PlacePhotoProvider.parsePhoto(place.id, "Example.jpg", metadata))
        metadata.put("descriptionurl", "http://commons.wikimedia.org/wiki/File:Example.jpg")
        assertNull(PlacePhotoProvider.parsePhoto(place.id, "Example.jpg", metadata))
        metadata.put("descriptionurl", "https://commons.wikimedia.org/wiki/File:Example.jpg")
        metadata.getJSONObject("extmetadata").getJSONObject("LicenseUrl")
            .put("value", "https://creativecommons.org.evil.invalid/licenses/by-sa/4.0")
        assertNull(PlacePhotoProvider.parsePhoto(place.id, "Example.jpg", metadata))
        metadata.getJSONObject("extmetadata").getJSONObject("LicenseUrl")
            .put("value", "https://creativecommons.org/licenses/by-sa/4.0")
        assertNotNull(PlacePhotoProvider.parsePhoto(place.id, "Example.jpg", metadata))
        metadata.getJSONObject("extmetadata").getJSONObject("LicenseShortName")
            .put("value", "Unknown")
        assertNull(PlacePhotoProvider.parsePhoto(place.id, "Example.jpg", metadata))
    }

    // 검증: Content-Length를 알 수 없어도 실제 본문이 2 MiB를 초과하면 IOException으로 거절하고 인증 헤더를 보내지 않는다.
    // 범위: 메모리 Buffer 응답을 읽는다. 느린 소켓 전송이나 Coil의 원본 크기·디코딩 제한을 확인하는 시험은 아니다.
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
            // Content-Length가 없어도 실제 읽은 바이트 수로 본문 상한을 적용했는지 확인한다.
        }
    }

    // 검증: 이미지 응답의 HTTP/로컬 주소 리다이렉트는 두 번째 요청 전에 차단하고 사용자 정보가 든 URL을 거절한다.
    // 범위: interceptor가 302를 직접 반환하므로 기본 OkHttp 클라이언트의 자동 리다이렉트 비활성화 설정은 별도로 검증해야 한다.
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

    // 검증: 이미지 조회 코루틴을 300ms 후 취소하면 해당 OkHttp Call도 취소된다.
    // 범위: interceptor가 취소 플래그를 기다린다. 서버 연결 종료나 UI 수명에 따른 취소는 이 항목의 검증 대상이 아니다.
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

    // 검증: 일치하는 TourAPI 장소·Type3 사진을 허용하고, 이름/주소/좌표 불일치·좌표 누락·모호한 복수 후보를 거절한다.
    // Type2·위장 호스트를 거절하며 공식 HTTP 이미지 URL은 HTTPS로 변환한다. 정확한 100m 경계는 확인하지 않는다.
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
        row.put("title", "군산근대역사박물관")
        assertNull(TourPlacePhotos.matchingPlace(place, listOf(row)))
        row.put("title", "옛군산세관").put("mapy", point.latitude + 0.01)
        assertNull(TourPlacePhotos.matchingPlace(place, listOf(row)))
        row.remove("mapy")
        assertNull(TourPlacePhotos.matchingPlace(place, listOf(row)))
        row.put("mapy", point.latitude)
        val otherContent = JSONObject(row.toString()).put("contentid", "456")
        assertNull(TourPlacePhotos.matchingPlace(place, listOf(row, otherContent)))
        assertNotNull(TourPlacePhotos.matchingPlace(place, listOf(row)))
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

    // 검증: 주소에 근거한 지역명 생략은 허용하되 다른 지역명이나 다른 지점명으로 사진을 연결하지 않는다.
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
