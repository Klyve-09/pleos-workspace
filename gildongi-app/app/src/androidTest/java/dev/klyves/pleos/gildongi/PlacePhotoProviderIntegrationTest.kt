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

/** Opt-in measurement of actual SDK image references, independent of model selection. */
@RunWith(AndroidJUnit4::class)
class PlacePhotoProviderIntegrationTest {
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
