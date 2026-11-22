package dev.klyves.pleos.gildongi

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import coil3.request.SuccessResult
import dev.klyves.pleos.gildongi.agent.contract.PhotoSource
import dev.klyves.pleos.gildongi.agent.contract.PlacePoint
import dev.klyves.pleos.gildongi.agent.contract.RecommendationPlace
import dev.klyves.pleos.gildongi.data.photo.PlacePhotoProvider
import dev.klyves.pleos.gildongi.data.photo.RecommendationImages
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

// 범위: livePhotos=true일 때 실제 TourAPI와 이미지 서버에 접속한다. 네트워크·키·외부 데이터에 의존한다.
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
    }
}
