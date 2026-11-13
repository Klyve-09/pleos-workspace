package dev.klyves.pleos.gildongi

import android.app.Application
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import coil3.request.SuccessResult
import com.kakaomobility.knsdk.KNCarFuel
import com.kakaomobility.knsdk.KNLanguageType
import com.kakaomobility.knsdk.KNSDK
import com.kakaomobility.knsdk.common.util.IntPoint
import com.kakaomobility.knsdk.common.util.MBR
import dev.klyves.pleos.gildongi.agent.contract.PhotoSource
import dev.klyves.pleos.gildongi.agent.contract.PlacePoint
import dev.klyves.pleos.gildongi.agent.contract.PlaceRequest
import dev.klyves.pleos.gildongi.agent.contract.RecommendationPlace
import dev.klyves.pleos.gildongi.agent.travel.GildongiTravelPolicy
import dev.klyves.pleos.gildongi.data.photo.PlacePhotoProvider
import dev.klyves.pleos.gildongi.data.photo.RecommendationImages
import dev.klyves.pleos.gildongi.data.place.KakaoRecommendationPlaces
import dev.klyves.pleos.kakaonavi.KakaoNavigator
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

// 범위: livePhotos=true일 때 실제 Kakao·사진 공급원에 접속한다. 네트워크·키·외부 데이터에 의존한다.
// 장소 선택 모델과 화면은 거치지 않으며, 인수 미지정으로 건너뛴 결과를 실서비스 검증으로 세지 않는다.
@RunWith(AndroidJUnit4::class)
class PlacePhotoProviderIntegrationTest {
    // 검증: 수동 지정한 군산근대역사박물관이 TourAPI 사진과 연결되고 Coil이 960px 이내로 디코딩하는지 확인한다.
    // 범위: 이 장소의 실제 후보 조회·경로 검증은 생략하며, 사진 내용의 장소 일치는 사람의 시각 검토가 필요하다.
    @Test
    fun tourApiReturnsARealImageForTheVerifiedMuseum() = runBlocking {
        assumeTrue(InstrumentationRegistry.getArguments().getString("livePhotos") == "true")
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val point = PlacePoint(35.991093, 126.712025)
        val place = RecommendationPlace(
            "fixture:museum",
            "군산근대역사박물관",
            "전북특별자치도 군산시 해망로 240",
            point,
            point,
            null,
        )
        val photo = PlacePhotoProvider.create(context).find(place)
        assertNotNull("TourAPI did not return a matching photo", photo)
        assertEquals(PhotoSource.TOUR_API, requireNotNull(photo).source)
        assertTrue(photo.url.startsWith("https://tong.visitkorea.or.kr/"))
        val result = RecommendationImages.loader(
            context,
        ).execute(RecommendationImages.request(context, photo))
        val bitmap = (result as? SuccessResult)?.image
        assertNotNull("Actual photo download failed", bitmap)
        assertTrue(requireNotNull(bitmap).width in 1..960)
        assertTrue(bitmap.height in 1..960)
        context.cacheDir.resolve("tour-photo-result.json").writeText(
            JSONObject()
                .put("source", photo.source.name).put("photoId", photo.id)
                .put("width", bitmap.width).put("height", bitmap.height)
                .put("license", photo.license).toString(),
        )
    }

    // 검증: 실제 Kakao 주변 조회의 성공과 전체 결과 한 건 이상을 확인하고 사진 필드·매칭 결과를 파일에 기록한다.
    // 검토: 각 유형의 결과, imageUrl 존재, 후속 사진 매칭 성공에는 assertion이 없어 사진 미연결이어도 통과한다.
    @Test
    fun measureImagesReturnedByNearbyPlaceSearch() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("livePhotos") == "true")
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val ready = CountDownLatch(1)
        var error: String? = null
        instrumentation.runOnMainSync {
            KakaoNavigator.install(context.applicationContext as Application)
            KNSDK.initializeWithAppKey(
                BuildConfig.KAKAO_NATIVE_APP_KEY,
                BuildConfig.VERSION_NAME,
                "pleos",
                "photo-provider-verification",
                KNLanguageType.KNLanguageType_KOREAN,
            ) {
                error = it?.code
                ready.countDown()
            }
        }
        assertTrue("SDK authentication timed out", ready.await(60, TimeUnit.SECONDS))
        assertNull(error)
        val report = JSONArray()
        for ((category, latitude, longitude) in listOf(
            Triple(30, 35.989, 126.711),
            Triple(20, 37.394268, 126.956852),
            Triple(72, 35.989, 126.711),
        )) {
            val resultReady = CountDownLatch(1)
            val point = KNSDK.convertWGS84ToKATEC(longitude, latitude)
            val bounds = MBR(
                IntPoint(point.x.toInt() - 3_000, point.y.toInt() - 3_000),
                IntPoint(point.x.toInt() + 3_000, point.y.toInt() + 3_000),
            )
            instrumentation.runOnMainSync {
                KNSDK.reqPoiSearchAround(category, KNCarFuel.KNCarFuel_Electric, point, bounds) {
                        failure,
                        result,
                    ->
                    error = failure?.code
                    result?.poiList.orEmpty().take(10).forEach {
                        report.put(
                            JSONObject().put("category", category).put("name", it.name)
                                .put("imageUrl", it.imageUrl).put("id", it.poiId),
                        )
                    }
                    resultReady.countDown()
                }
            }
            assertTrue("POI lookup timed out", resultReady.await(30, TimeUnit.SECONDS))
            assertNull(error)
        }
        context.cacheDir.resolve("place-photo-provider-report.json").writeText(report.toString(2))
        assertTrue("No nearby results", report.length() > 0)
        runBlocking {
            val places = KakaoRecommendationPlaces()
                .search(
                    GildongiTravelPolicy.query(
                        PlaceRequest.ATTRACTION,
                        PlacePoint(35.991074, 126.711234),
                    ),
                ).take(3)
            val matches = JSONArray()
            for (place in places) {
                val photo = PlacePhotoProvider.create(context).find(place)
                matches.put(
                    JSONObject().put("name", place.name).put("address", place.address)
                        .put(
                            "latitude",
                            place.point.latitude,
                        ).put("longitude", place.point.longitude)
                        .put("matched", photo != null)
                        .put("source", photo?.source?.name.orEmpty()),
                )
            }
            context.cacheDir.resolve("kakao-photo-matching.json").writeText(matches.toString(2))
        }
    }
}
