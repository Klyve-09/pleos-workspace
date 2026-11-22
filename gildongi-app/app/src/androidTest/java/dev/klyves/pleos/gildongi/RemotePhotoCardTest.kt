package dev.klyves.pleos.gildongi

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Bundle
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import coil3.ImageLoader
import coil3.request.ImageRequest
import dev.klyves.pleos.gildongi.agent.contract.GildongiJourneySession
import dev.klyves.pleos.gildongi.agent.contract.PhotoSource
import dev.klyves.pleos.gildongi.agent.contract.PlacePhoto
import dev.klyves.pleos.gildongi.agent.contract.PlacePoint
import dev.klyves.pleos.gildongi.agent.contract.PlaceRequest
import dev.klyves.pleos.gildongi.agent.contract.RecommendationPlace
import dev.klyves.pleos.gildongi.agent.contract.RecommendationStatus
import dev.klyves.pleos.gildongi.agent.contract.RoadEstimate
import dev.klyves.pleos.gildongi.agent.contract.TourContentType
import dev.klyves.pleos.gildongi.agent.contract.TourPlace
import dev.klyves.pleos.gildongi.agent.contract.TourPlaceDetails
import dev.klyves.pleos.gildongi.agent.contract.VerifiedPlace
import dev.klyves.pleos.gildongi.app.di.GildongiCoilPhotoImages
import dev.klyves.pleos.gildongi.app.di.GildongiPlaceContentAdapter
import dev.klyves.pleos.gildongi.data.network.RecommendationHttp
import dev.klyves.pleos.gildongi.data.photo.PlacePhotoProvider
import dev.klyves.pleos.gildongi.data.place.tour.TourApi
import dev.klyves.pleos.gildongi.output.recommendation.RecommendationAction
import dev.klyves.pleos.gildongi.output.recommendation.RecommendationCard
import dev.klyves.pleos.gildongi.output.recommendation.RecommendationCardEntry
import dev.klyves.pleos.gildongi.output.recommendation.RecommendationOutput
import dev.klyves.pleos.gildongi.ui.composition.LocalGildongiPhotoImages
import dev.klyves.pleos.gildongi.ui.contract.GildongiPhotoImages
import dev.klyves.pleos.gildongi.ui.contract.GildongiPlaceContent
import dev.klyves.pleos.gildongi.ui.recommendation.GildongiResultCard
import dev.klyves.pleos.gildongi.ui.theme.GildongiTheme
import java.io.IOException
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

// 범위: 실제 A2UI 카드·사진 포트·Coil을 렌더링하되 MainActivity 콘텐츠를 단일 카드로 교체한다.
// Home의 차량 제한·카드 만료·실제 추천 생성은 우회한다.
@RunWith(AndroidJUnit4::class)
class RemotePhotoCardTest {
    @get:Rule val compose = createEmptyComposeRule()
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val museum = InstrumentationRegistry.getArguments().getString("photoVenue") == "museum"
    private val point = if (museum) {
        PlacePoint(35.991093, 126.712025)
    } else {
        PlacePoint(35.991074, 126.711234)
    }
    private val place = RecommendationPlace(
        if (museum) "fixture:museum" else "fixture:customs",
        if (museum) "군산근대역사박물관" else "옛군산세관",
        if (museum) "전북특별자치도 군산시 해망로 240" else "해망로 244-7",
        point,
        point,
        null,
    )
    private val original = RecommendationCardEntry(
        1,
        GildongiJourneySession("test", 1, 1, null),
        RecommendationCard.Place(
            VerifiedPlace(place, RoadEstimate(500, 60), null, PlaceRequest.ATTRACTION),
        ),
        Long.MAX_VALUE,
    )

    // 검증: 실제 원격 사진 로딩 후 UI에 전달된 메타데이터의 공급자·저작자·라이선스·권리 링크를 화면과 대조한다.
    // 장소 정보 출처를 따로 확인하고, 카드를 닫으면 사진과 권리 표기가 사라지는지 검사한다.
    // 범위: livePhotos=true일 때만 실행한다. 기본 실행에서는 건너뛰며 네트워크·공급자 데이터·선택한 장소·런타임 키에 영향을 받는다.
    @Test
    fun actualNetworkPhotoIsShownInA2uiAndRemovedWithTheCard() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("livePhotos") == "true")
        val content = RecordingPlaceContent(GildongiPlaceContentAdapter(context))
        val current = mutableStateOf<RecommendationCardEntry?>(original)
        withCard {
            GildongiTheme {
                current.value?.let { entry ->
                    GildongiResultCard(entry, RecommendationOutput(), { _, _, _ -> }, content)
                }
            }
        }.use {
            compose.onNodeWithTag("recommendation-title").assertTextContains(place.name)
            compose.waitUntil(15_000) {
                compose.onAllNodesWithTag("recommendation-place-photo")
                    .fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithTag("recommendation-a2ui").assertExists()
            compose.onNodeWithTag("recommendation-place-photo").assertIsDisplayed()
            val photo = requireNotNull(content.completed(place.id)?.photo)
            assertEquals(place.id, photo.placeKey)
            compose.onNodeWithTag("recommendation-photo-credit").assertPhotoCredit(context, photo)
            // 사진이 TourAPI에서 왔더라도 이 고정 장소에는 TourAPI 장소 정보가 연결되어 있지 않다.
            assertNull(place.tour)
            assertPlaceSource(place)
            InstrumentationRegistry.getInstrumentation().sendStatus(
                0,
                Bundle().apply { putString("photoOutcome", photo.source.name) },
            )
            compose.runOnIdle { current.value = null }
            compose.waitUntil(3_000) {
                compose.onAllNodesWithTag("recommendation-result").fetchSemanticsNodes().isEmpty()
            }
            compose.onNodeWithTag("recommendation-place-photo").assertDoesNotExist()
            compose.onNodeWithTag("recommendation-photo-credit").assertDoesNotExist()
        }
    }

    // 검증: Kakao 장소+TourAPI 사진, TourAPI 장소+Wikimedia 사진을 차례로 표시해 두 출처가 섞이지 않는지 확인한다.
    // 범위: 사진 메타데이터와 Bitmap은 고정값이며 실제 공급자 매칭·통신 대신 A2UI·Coil 성공·권리 표기를 검사한다.
    @Test
    fun placeInformationAndPhotoRightsKeepTheirIndependentSources() {
        val kakao = place.copy(id = "kakao:fixture", providerId = "kakao:fixture")
        val tour = kakao.copy(
            id = "tour:fixture",
            providerId = "tour:fixture",
            tour = TourPlace("456", TourContentType.ATTRACTION, null, null, null),
        )
        val tourPhoto = PlacePhoto(
            kakao.id,
            "tour-photo",
            "https://tong.visitkorea.or.kr/fixture.jpg",
            "https://www.data.go.kr/data/15101578/openapi.do",
            "한국관광공사",
            "KOGL 3",
            "https://www.kogl.or.kr/info/licenseType3.do",
            PhotoSource.TOUR_API,
        )
        val wikiPhoto = PlacePhoto(
            tour.id,
            "wiki-photo",
            "https://upload.wikimedia.org/fixture.jpg",
            "https://commons.wikimedia.org/wiki/File:Fixture.jpg",
            "<b>사진가</b>",
            "CC BY-SA 4.0",
            "https://creativecommons.org/licenses/by-sa/4.0/",
            PhotoSource.WIKIMEDIA,
        )
        val content = RecordingPlaceContent(
            fixedContent(mapOf(kakao.id to tourPhoto, tour.id to wikiPhoto)),
        )
        val current = mutableStateOf(entry(kakao, 1))
        BitmapPhotoImages(context).use { images ->
            withCard(images) {
                GildongiTheme {
                    GildongiResultCard(
                        current.value,
                        RecommendationOutput(),
                        { _, _, _ -> },
                        content,
                    )
                }
            }.use {
                awaitPhoto(tourPhoto)
                assertPlaceSource(kakao)
                compose.onNodeWithTag("recommendation-photo-credit")
                    .assertPhotoCredit(context, tourPhoto)
                assertEquals(tourPhoto, content.completed(kakao.id)?.photo)
                compose.runOnIdle { current.value = entry(tour, 2) }
                awaitPhoto(wikiPhoto)
                assertPlaceSource(tour)
                compose.onNodeWithTag("recommendation-photo-credit")
                    .assertPhotoCredit(context, wikiPhoto)
                assertEquals(wikiPhoto, content.completed(tour.id)?.photo)
            }
        }
    }

    // 검증: 사진 메타데이터가 없으면 이미지 요청·권리 표기를 만들지 않고 장소 설명·출처·저장 이벤트 전달을 유지한다.
    // 범위: 공급자의 사진 없음 응답을 고정한다. 실제 통신/디코딩 실패와 저장 Controller의 처리는 별도 검증이다.
    @Test
    fun missingPhotoKeepsTheTextCardAndItsActions() {
        val content = RecordingPlaceContent(fixedContent(mapOf(place.id to null)))
        val actions = CopyOnWriteArrayList<Triple<RecommendationAction, Long, Long>>()
        val output = RecommendationOutput(
            status = RecommendationStatus.SELECTED,
            current = original,
            position = 1,
            count = 1,
            actionRevision = 7,
        )
        val images = object : GildongiPhotoImages {
            override fun loader(context: Context): ImageLoader = error("사진이 없으면 로더를 요청하지 않는다")
            override fun request(context: Context, photo: PlacePhoto): ImageRequest =
                error("사진이 없으면 이미지 요청을 만들지 않는다")
        }
        withCard(images) {
            GildongiTheme {
                GildongiResultCard(original, output, { selected, cardId, revision ->
                    actions += Triple(selected, cardId, revision)
                }, content)
            }
        }.use {
            compose.waitUntil(3_000) { content.completed(place.id) != null }
            assertNull(content.completed(place.id)?.photo)
            compose.onNodeWithTag("recommendation-title").assertTextContains(place.name)
            assertPlaceSource(place)
            compose.onNodeWithTag("recommendation-place-photo").assertDoesNotExist()
            compose.onNodeWithTag("recommendation-photo-credit").assertDoesNotExist()
            compose.onNodeWithTag("recommendation-a2ui").assertExists()
            compose.onNodeWithTag("recommendation-save").performClick()
            // A2UI는 별도 processor→Channel→LaunchedEffect로 이벤트를 전달하므로 클릭 반환 직후 완료를 가정하지 않는다.
            compose.waitUntil(3_000) { actions.isNotEmpty() }
            assertEquals(
                listOf(Triple(RecommendationAction.SAVE, original.id, output.actionRevision)),
                actions.toList(),
            )
        }
    }

    // 검증: 긴 실제 형식의 장소명·주소는 한 줄, 공급자 소개는 두 줄로 표시하고 원문 의미 텍스트·경로·출처를 유지한다.
    // 범위: 장소와 소개는 고정값이며 실제 추천·사진 조회 대신 A2UI의 표시 한도와 필수 사실 노출을 검사한다.
    @Test
    fun longPlaceContentKeepsTheCardCompactAndPreservesFacts() {
        val address = "전북특별자치도 군산시 해망로 240 상세 건물과 층 안내 ".repeat(5).trim()
        val overview = "군산의 역사와 문화를 소개하는 전시 공간입니다. ".repeat(12).trim()
        val tour = TourPlace("compact-fixture", TourContentType.ATTRACTION, null, null, null)
        val longPlace = place.copy(
            name = "군산근대역사박물관과 주변 역사문화 전시 공간 ".repeat(5).trim(),
            address = address,
            tour = tour,
        )
        val content = object : GildongiPlaceContent {
            override suspend fun photo(place: RecommendationPlace): PlacePhoto? = null
            override suspend fun details(tour: TourPlace) = TourPlaceDetails(overview, null, null)
        }
        withCard {
            GildongiTheme {
                GildongiResultCard(entry(longPlace, 1), RecommendationOutput(), { _, _, _ ->
                }, content)
            }
        }.use {
            compose.waitUntil(3_000) {
                compose.onAllNodesWithTag(
                    "recommendation-overview",
                ).fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithTag("recommendation-title").assertTextEquals(longPlace.name)
                .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { getLayout ->
                    val layouts = mutableListOf<TextLayoutResult>()
                    assertTrue(getLayout(layouts))
                    assertEquals(1, layouts.single().lineCount)
                    assertTrue(layouts.single().isLineEllipsized(0))
                }
            // 이 fixture에는 공급자 장소 ID가 없어 주소·경로 외에 지도 연결 불가 안내도 유지해야 한다.
            assertFalse(longPlace.isMappable)
            compose.onAllNodesWithTag("recommendation-detail-line").assertCountEquals(3)
            compose.onNodeWithText(context.getString(R.string.recommendation_unmapped))
                .assertIsDisplayed()
            compose.onNodeWithText(address).assertTextEquals(address)
                .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { getLayout ->
                    val layouts = mutableListOf<TextLayoutResult>()
                    assertTrue(getLayout(layouts))
                    assertEquals(1, layouts.single().lineCount)
                }
            compose.onNodeWithTag("recommendation-overview").assertTextEquals(overview)
                .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { getLayout ->
                    val layouts = mutableListOf<TextLayoutResult>()
                    assertTrue(getLayout(layouts))
                    assertEquals(2, layouts.single().lineCount)
                    assertTrue(layouts.single().isLineEllipsized(1))
                }
            compose.onNodeWithText(context.getString(R.string.recommendation_road, 500, 60))
                .assertIsDisplayed()
            assertPlaceSource(longPlace)
        }
    }

    // 카드를 닫으면 진행 중인 사진 조회가 취소되고 사진도 사라지는지 확인한다.
    // 범위: 응답을 주지 않는 interceptor로 조회를 붙잡는다. Coil 이미지 다운로드 취소·차량 제한·세션 교체에 따른 취소는 이 항목에서 확인하지 않는다.
    @Test
    fun leavingTheCardCancelsAnUnfinishedPhotoLookup() {
        val started = AtomicBoolean(false)
        val cancelled = AtomicBoolean(false)
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            started.set(true)
            while (!chain.call().isCanceled()) Thread.sleep(10)
            cancelled.set(true)
            throw IOException("Cancelled")
        }.build()
        val provider = PlacePhotoProvider(RecommendationHttp(client))
        val current = mutableStateOf<RecommendationCardEntry?>(original)
        withCard {
            GildongiTheme {
                current.value?.let { entry ->
                    GildongiResultCard(
                        entry,
                        RecommendationOutput(),
                        { _, _, _ -> },
                        GildongiPlaceContentAdapter(provider, TourApi()),
                    )
                }
            }
        }.use {
            compose.waitUntil(3_000) { started.get() }
            compose.runOnIdle { current.value = null }
            compose.waitUntil(3_000) { cancelled.get() }
            compose.onNodeWithTag("recommendation-place-photo").assertDoesNotExist()
            compose.onNodeWithTag("recommendation-result").assertDoesNotExist()
        }
    }

    private fun entry(place: RecommendationPlace, id: Long) = original.copy(
        id = id,
        card = RecommendationCard.Place(
            VerifiedPlace(place, RoadEstimate(500, 60), null, PlaceRequest.ATTRACTION),
        ),
    )

    private fun fixedContent(photos: Map<String, PlacePhoto?>) = object : GildongiPlaceContent {
        override suspend fun photo(place: RecommendationPlace): PlacePhoto? {
            check(place.id in photos)
            return photos[place.id]
        }
        override suspend fun details(tour: TourPlace): TourPlaceDetails? = null
    }

    private fun awaitPhoto(photo: PlacePhoto) {
        val credit = hasTestTag("recommendation-photo-credit") and
            hasText(photo.license, substring = true)
        compose.waitUntil("Photo with ${photo.license} credit is rendered", 10_000) {
            compose.onAllNodes(credit).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("recommendation-place-photo").assertIsDisplayed()
    }

    private fun assertPlaceSource(place: RecommendationPlace) {
        val expected = if (place.tour == null) {
            R.string.recommendation_kakao_source
        } else {
            R.string.recommendation_tour_source
        }
        val absent = if (place.tour == null) {
            R.string.recommendation_tour_source
        } else {
            R.string.recommendation_kakao_source
        }
        compose.onNodeWithText(context.getString(expected)).assertExists()
        compose.onNodeWithText(context.getString(absent)).assertDoesNotExist()
    }

    // 이미지 포트만 메모리 Bitmap으로 교체해 네트워크 없이 실제 Coil 성공 경로를 통과한다.
    private class BitmapPhotoImages(context: Context) :
        GildongiPhotoImages,
        AutoCloseable {
        private val bitmap = Bitmap.createBitmap(4, 3, Bitmap.Config.ARGB_8888)
        private val loader = ImageLoader.Builder(context).build()

        override fun loader(context: Context) = loader
        override fun request(context: Context, photo: PlacePhoto) = ImageRequest.Builder(context)
            .data(bitmap).build()

        override fun close() {
            loader.shutdown()
            bitmap.recycle()
        }
    }

    private fun withCard(
        images: GildongiPhotoImages = GildongiCoilPhotoImages,
        content: @androidx.compose.runtime.Composable () -> Unit,
    ): ActivityScenario<MainActivity> {
        val scenario = ActivityScenario.launch<MainActivity>(
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
        scenario.onActivity { activity ->
            activity.setContentView(
                ComposeView(activity).apply {
                    setContent {
                        CompositionLocalProvider(
                            LocalGildongiPhotoImages provides images,
                        ) { content() }
                    }
                },
            )
        }
        return scenario
    }
}
