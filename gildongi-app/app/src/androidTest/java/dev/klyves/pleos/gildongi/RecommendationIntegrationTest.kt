package dev.klyves.pleos.gildongi

import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import android.view.View
import android.view.ViewGroup
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.AnnotatedString
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.kakaomobility.knsdk.KNSDK
import com.kakaomobility.knsdk.common.soundplayer.KNSoundPlayer
import com.kakaomobility.knsdk.common.util.FloatPoint
import com.kakaomobility.knsdk.map.knmapview.KNMapView
import dev.klyves.pleos.gildongi.agent.contract.PlacePoint
import dev.klyves.pleos.gildongi.agent.contract.RecommendationPlace
import dev.klyves.pleos.gildongi.agent.contract.RecommendationStatus
import dev.klyves.pleos.gildongi.agent.contract.TourContentType
import dev.klyves.pleos.gildongi.agent.contract.VerifiedPlace
import dev.klyves.pleos.gildongi.context.engine.TripContextEngine
import dev.klyves.pleos.gildongi.context.model.TripConflict
import dev.klyves.pleos.gildongi.context.model.TripMotion
import dev.klyves.pleos.gildongi.context.model.TripSignal
import dev.klyves.pleos.gildongi.input.gleo.JourneyGleoAction
import dev.klyves.pleos.gildongi.output.recommendation.RecommendationCard
import dev.klyves.pleos.gildongi.output.recommendation.RecommendationOutput
import dev.klyves.pleos.gildongi.output.status.GildongiServiceState
import dev.klyves.pleos.tts.PlaybackPhase
import dev.klyves.pleos.vehicle.SignalStatus
import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

// 범위: MainActivity에서 실제 Kakao·TourAPI·모델·TTS를 연결하는 선택 실행 계측이다.
// liveRecommendation=true, fixtureLatitude/Longitude, P·0, 정지 GPS, 권한·키가 필요하다.
// 미지정은 건너뛰기이며 실서비스 데이터·날짜·응답 시간에 의존한다. Gleo 명령은 발화 대신 Intent로 전달한다.
@RunWith(AndroidJUnit4::class)
class RecommendationIntegrationTest {
    @get:Rule val compose = createEmptyComposeRule()
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    // Gleo 추천 카드의 장소 출처와 Activity 재생성 이후 저장 표시를 확인한다.
    // 범위: tourPhoto=true는 사진 공급자를 고정하지 않고 로딩된 사진의 권리 문구·링크 또는 사진 없는 텍스트 복구를 검사한다.
    // 장소 정보가 Kakao여도 사진은 TourAPI일 수 있다. 차량 제한 전환은 vehicleTransitions=true와 외부 주입이 필요하다.
    @Test
    fun travelGleoCardKeepsSavedPlaceWithOptionalRemotePhoto() = withJourney(
        "군산 관광명소를 보러 여행 중",
    ) { _, scenario ->
        val place = requestGleoPlace(scenario).place
        val photo = compose.onNodeWithTag("recommendation-place-photo")
        compose.onNodeWithText(
            context.getString(
                if (place.tour == null) {
                    R.string.recommendation_kakao_source
                } else {
                    R.string.recommendation_tour_source
                },
            ),
        ).assertExists()
        compose.onNodeWithTag("recommendation-a2ui").assertExists()
        if (InstrumentationRegistry.getArguments().getString("tourPhoto") == "true") {
            assertOptionalPhotoContract(scenario)
        }
        click("recommendation-save")
        waitFor("recommendation-saved")
        scenario.recreate()
        waitFor("recommendation-saved")
        if (InstrumentationRegistry.getArguments().getString("vehicleTransitions") == "true") {
            // 범위: 로그는 호스트의 신호 변경 시점이다. 테스트 자체는 기어·차속을 바꾸지 않는다.
            Log.i("GildongiPhotoCheck", "signal-wait")
            waitFor("restricted-home")
            photo.assertDoesNotExist()
            compose.onNodeWithTag("recommendation-save").assertDoesNotExist()
            Log.i("GildongiPhotoCheck", "park")
            waitFor("recommendation-saved")
            Log.i("GildongiPhotoCheck", "moving")
            waitFor("restricted-home")
            photo.assertDoesNotExist()
            compose.onNodeWithTag("recommendation-select").assertDoesNotExist()
        }
    }

    // 검증: 여행 중 Gleo 기본 추천이 출근용 유형이 아니며 현재 선택 장소 이름을 화면에 표시하는지 확인한다.
    @Test
    fun parkedTravelGleoRequestShowsAPlace() = withJourney("군산으로 여행 중") { _, scenario ->
        val result = requestGleoPlace(scenario)
        assertFalse(result.category.commute)
        assertPlaceTitleDisplayed(result.place.name)
    }

    // 검증: 전달한 이동 상황을 제목에 유지하고 숙박 또는 전시 유형·출처·관련 상세 정보를 표시하는지 확인한다.
    // contextKind=lodging 인수로 숙박 분기를 선택한다.
    @Test
    fun contextualRecommendationUsesTheGleoSituation() {
        val lodging = InstrumentationRegistry.getArguments().getString("contextKind") == "lodging"
        val situation = if (lodging) "가족과 군산으로 1박 2일 여행 중" else "서울 전시를 보러 여행 중"
        withJourney(situation) { _, scenario ->
            compose.onNodeWithTag("journey-title").assertTextContains(situation)
            val place = requestGleoPlace(scenario).place
            val expected = if (lodging) TourContentType.LODGING else TourContentType.EVENT
            assertEquals(expected, place.tour?.type)
            compose.onNodeWithText(
                context.getString(R.string.recommendation_tour_source),
            ).assertExists()
            if (lodging) {
                val checkIn = context.getString(R.string.recommendation_lodging_check_in, "").trim()
                compose.waitUntil(6_000) {
                    compose.onAllNodesWithText(checkIn, substring = true)
                        .fetchSemanticsNodes().isNotEmpty()
                }
            } else {
                val event = requireNotNull(place.tour?.event)
                compose.onNodeWithText(event.start.toString(), substring = true).assertExists()
            }
            assertPlaceTitleDisplayed(place.name)
        }
    }

    // 검증: 카드와 Kakao 핀의 선택·좌표를 연결하고, 명시 확인 전 안내가 없으며 확인 후 같은 장소 접근 좌표로 안내하는지 확인한다.
    // 범위: 차량 제한·경로 계산 취소 분기는 각각 vehicleTransitions/cancelRouting과 외부 조작이 있어야 실행한다.
    @Test
    fun travelGleoCardAndPinRequireDestinationConfirmation() = withJourney(
        "군산으로 여행 중",
    ) { trip, scenario ->
        val place = requestGleoPlace(scenario).place
        val markerId = requireNotNull(place.providerId)
        assertSelectedMarker(scenario, place)
        click("recommendation-show-on-map")
        tapMarker(scenario, markerId)
        assertPlaceTitleDisplayed(place.name)
        assertSelectedMarker(scenario, place)
        assertFalse(trip.value.snapshot.navigation.guiding)
        click("recommendation-select")
        waitFor("recommended-destination-dialog")
        assertEquals(place.name, taggedText("recommended-destination-name"))
        assertFalse(trip.value.snapshot.navigation.guiding)
        if (InstrumentationRegistry.getArguments().getString("vehicleTransitions") == "true") {
            Log.i("GildongiMapCheck", "signal-wait")
            waitFor("restricted-home")
            compose.onNodeWithTag("recommended-destination-dialog").assertDoesNotExist()
            scenario.onActivity {
                val markers = findMap(it.window.decorView)?.getMarkers().orEmpty()
                assertTrue(markers.none { it.info == markerId })
            }
            Log.i("GildongiMapCheck", "park")
            compose.waitUntil(15_000) { taggedText("recommendation-title") == place.name }
            waitFor("recommendation-select")
            compose.onNodeWithTag("recommended-destination-dialog").assertDoesNotExist()
            click("recommendation-select")
        }
        if (InstrumentationRegistry.getArguments().getString("cancelRouting") == "true") {
            Log.i("GildongiMapCheck", "delay-route")
            // 호스트가 확정 요청 전에 네트워크 지연을 주입해야 한다. 이 코드는 지연 설정을 수행하지 않는다.
            SystemClock.sleep(1_000)
            click("confirm-recommended-destination")
            compose.waitUntil(5_000) {
                taggedText("navigation-status") == context.getString(R.string.navigation_routing)
            }
            Log.i("GildongiMapCheck", "routing")
            waitFor("restricted-home")
            compose.waitUntil(5_000) {
                taggedText("navigation-status") ==
                    context.getString(R.string.navigation_route_cancelled)
            }
            Log.i("GildongiMapCheck", "restore-route")
            SystemClock.sleep(4_000)
            assertFalse(trip.value.snapshot.navigation.guiding)
            assertEquals(null, trip.value.snapshot.navigation.destination)
            waitFor("recommendation-select")
            click("recommendation-select")
        }
        click("confirm-recommended-destination")
        compose.waitUntil(35_000) {
            val state = trip.value.snapshot
            state.navigation.guiding && state.routeProgress != null
        }
        val destination = requireNotNull(trip.value.snapshot.navigation.destination)
        assertEquals(place.name, destination.name)
        assertEquals(place.approach.latitude, destination.latitude, 0.0)
        assertEquals(place.approach.longitude, destination.longitude, 0.0)
        waitFor("navigation-metrics")
    }

    // 출근 추천이 보류되거나 추천할 장소가 없으면 기존 안내를 유지한다.
    // 선택 결과가 있을 때만 확인 취소·재확정 뒤 목적지 교체를 검사한다. 어떤 분기를 실행했는지 결과 상태를 기록한다.
    // 범위: 실서버가 비선택을 반환한 실행은 목적지 교체 성공 검증으로 세지 않는다. 통신·인증 오류는 정상 결과로 허용하지 않는다.
    @Test
    fun commuteGleoDecisionPreservesGuidanceUntilPlaceConfirmation() = withJourney(
        "안양으로 출근 중",
    ) { trip, scenario ->
        startCommuteGuidance(trip)
        val revision = requireNotNull(trip.value.snapshot.navigation.routeRevision)
        val outcome = requestGleoDecision(scenario)
        assertTrue(trip.value.snapshot.navigation.guiding)
        assertEquals(revision, trip.value.snapshot.navigation.routeRevision)
        compose.onNodeWithTag("navigation-destination").assertTextContains("안양시청")
        compose.onNodeWithTag("recommendation-read").assertDoesNotExist()
        if (outcome != RecommendationStatus.SELECTED) return@withJourney

        val result = selectedRecommendation(scenario)
        assertTrue(result.category.commute && result.detour != null)
        val placeName = result.place.name
        assertPlaceTitleDisplayed(placeName)
        click("recommendation-select")
        click("cancel-recommended-destination")
        assertEquals(revision, trip.value.snapshot.navigation.routeRevision)
        click("recommendation-select")
        assertEquals(placeName, taggedText("recommended-destination-name"))
        click("confirm-recommended-destination")
        compose.waitUntil(35_000) {
            val state = trip.value.snapshot.navigation
            state.guiding &&
                state.routeRevision != revision &&
                state.destination?.name == placeName
        }
    }

    // 검증: 안내 음성 중으로 알린 동안 Gleo 추천 결과 낭독을 보류하고 종료 신호 뒤 완료하며 기존 경로를 유지하는지 확인한다.
    // 범위: 추천 없음·판단 보류도 허용한다. 실제 안내 음성 재생·3초 대기 초과·낭독 도중 새 안내에 의한 중단은 검사하지 않는다.
    @Test
    fun commuteVoiceReplyWaitsForNavigationAudioAndKeepsGuidance() = withJourney(
        "안양으로 출근 중",
    ) { trip, scenario ->
        startCommuteGuidance(trip)
        val revision = requireNotNull(trip.value.snapshot.navigation.routeRevision)
        lateinit var output: StateFlow<RecommendationOutput>
        lateinit var services: StateFlow<GildongiServiceState>
        lateinit var launchIntent: Intent
        scenario.onActivity {
            output = it.recommendationOutput
            services = it.serviceState
            launchIntent = it.intent
            KNSoundPlayer.also { player ->
                // 범위: 실제 SDK observer를 호출하지만 음성 시작 콜백은 직접 주입한다. 실제 소리 발생의 증거는 아니다.
                requireNotNull(player.delegate).soundPlayerWillPlaySounds(player)
            }
        }
        try {
            context.startActivity(
                Intent(JourneyGleoAction.RECOMMEND_FUNCTION).setPackage(context.packageName)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
            compose.waitUntil(15_000) {
                output.value.status in setOf(
                    RecommendationStatus.SELECTED,
                    RecommendationStatus.NO_PLACE,
                    RecommendationStatus.DEFERRED,
                )
            }
            assertEquals(PlaybackPhase.STOPPED, services.value.playback.phase)
            if (output.value.status == RecommendationStatus.SELECTED) {
                val place = (output.value.current?.card as RecommendationCard.Place).place
                assertTrue(place.category.commute && place.detour != null)
            }
            scenario.onActivity {
                KNSoundPlayer.also { player ->
                    requireNotNull(player.delegate).soundPlayerDidFinishPlaySounds(player)
                }
            }
            compose.waitUntil(15_000) { services.value.playback.phase == PlaybackPhase.COMPLETE }
            assertTrue(trip.value.snapshot.navigation.guiding)
            assertEquals(revision, trip.value.snapshot.navigation.routeRevision)
            compose.onNodeWithTag("navigation-destination").assertTextContains("안양시청")
        } finally {
            // ActivityScenario가 시작 Intent와 일치하는 수명 이벤트를 추적하도록 원래 Intent를 복구한다.
            scenario.onActivity { it.intent = launchIntent }
        }
    }

    private fun startCommuteGuidance(trip: StateFlow<TripContextEngine.State>) {
        click("choose-destination")
        setDestinationField("name", "안양시청")
        setDestinationField("latitude", "37.394268")
        setDestinationField("longitude", "126.956852")
        compose.onNodeWithTag("confirm-destination").performClick()
        awaitCommuteGuidance(trip)
    }

    private fun awaitCommuteGuidance(trip: StateFlow<TripContextEngine.State>) {
        compose.waitUntil(45_000) {
            val current = trip.value.snapshot
            current.navigation.guiding &&
                (current.routeProgress?.remainingSeconds ?: 0) > 0 &&
                !current.vehicleGps.blocksRouteDecisions &&
                current.quality[TripSignal.LOCATION] == SignalStatus.AVAILABLE
        }
    }

    private fun withJourney(
        text: String,
        block: (StateFlow<TripContextEngine.State>, ActivityScenario<MainActivity>) -> Unit,
    ) {
        val arguments = InstrumentationRegistry.getArguments()
        assumeTrue(arguments.getString("liveRecommendation") == "true")
        val expected = PlacePoint(
            requireNotNull(arguments.getString("fixtureLatitude")).toDouble(),
            requireNotNull(arguments.getString("fixtureLongitude")).toDouble(),
        )
        ActivityScenario.launch<MainActivity>(journeyIntent(text)).use { scenario ->
            lateinit var trip: StateFlow<TripContextEngine.State>
            scenario.onActivity { trip = it.tripState }
            waitFor("native-navigation-map")
            compose.waitUntil(30_000) {
                val state = trip.value.snapshot
                state.motion == TripMotion.PARKED &&
                    state.quality[TripSignal.LOCATION] == SignalStatus.AVAILABLE &&
                    state.vehicleGps.status == TripConflict.CLEAR &&
                    state.location.wgs84?.let {
                        PlacePoint(it.latitude, it.longitude).distanceTo(expected) <= 30f
                    } == true
            }
            block(trip, scenario)
        }
    }

    private fun journeyIntent(text: String) = Intent(context.packageName + ".OPEN_JOURNEY_CONTEXT")
        .setPackage(context.packageName)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        .putExtra("situationText", text)

    private fun requestGleoPlace(scenario: ActivityScenario<MainActivity>): VerifiedPlace {
        assertEquals(RecommendationStatus.SELECTED, requestGleoDecision(scenario))
        return selectedRecommendation(scenario)
    }

    private fun selectedRecommendation(scenario: ActivityScenario<MainActivity>): VerifiedPlace {
        lateinit var place: VerifiedPlace
        scenario.onActivity {
            val card = it.recommendationOutput.value.current?.card as RecommendationCard.Place
            place = card.place
        }
        return place
    }

    private fun assertOptionalPhotoContract(scenario: ActivityScenario<MainActivity>) {
        lateinit var before: dev.klyves.pleos.gildongi.output.recommendation.RecommendationCardEntry
        scenario.onActivity { before = requireNotNull(it.recommendationOutput.value.current) }
        // 사진 조회(최대 6초)와 이미지 전송(5초) 예산 뒤에도 사진이 없으면 앱 계약의 텍스트 복구를 확인한다.
        // 사진 실패 원인을 UI에서 추정하지 않는다. 실제 사진 성공·정확한 메타데이터 대조는 RemotePhotoCardTest가 담당한다.
        val deadline = SystemClock.elapsedRealtime() + 16_000
        fun loaded() = compose.onAllNodesWithTag("recommendation-place-photo")
            .fetchSemanticsNodes().isNotEmpty()
        while (!loaded() && SystemClock.elapsedRealtime() < deadline) SystemClock.sleep(100)
        if (loaded()) {
            val photo = compose.onNodeWithTag("recommendation-place-photo")
            if (!photo.isDisplayed()) photo.performScrollTo()
            val source = compose.onNodeWithTag("recommendation-photo-credit")
                .assertValidPhotoCredit(context)
            InstrumentationRegistry.getInstrumentation().sendStatus(
                0,
                Bundle().apply { putString("photoOutcome", source.name) },
            )
        } else {
            compose.onNodeWithTag("recommendation-photo-credit").assertDoesNotExist()
            InstrumentationRegistry.getInstrumentation().sendStatus(
                0,
                Bundle().apply { putString("photoOutcome", "TEXT_FALLBACK") },
            )
        }
        assertPlaceTitleDisplayed((before.card as RecommendationCard.Place).place.place.name)
        compose.onNodeWithTag("recommendation-save").assertExists()
        scenario.onActivity {
            val after = requireNotNull(it.recommendationOutput.value.current)
            assertEquals("Photo completion must not select a different result", before.id, after.id)
            assertEquals(
                "Photo completion must not renew result expiry",
                before.expiresAt,
                after.expiresAt,
            )
        }
    }

    // 실서버 판단은 장소 존재를 보장하지 않는다. 실제 상태를 관측해 정상 비선택과 통신/설정 오류를 분리한다.
    private fun requestGleoDecision(
        scenario: ActivityScenario<MainActivity>,
    ): RecommendationStatus {
        lateinit var output: StateFlow<RecommendationOutput>
        scenario.onActivity { output = it.recommendationOutput }
        val statuses = CopyOnWriteArrayList<RecommendationStatus>()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            scope.launch { output.collect { statuses += it.status } }
            requestGleoRecommendation(scenario)
            compose.waitUntil("Request must start and reach a terminal result", 15_000) {
                RecommendationStatus.SEARCHING in statuses &&
                    output.value.status !in setOf(
                        RecommendationStatus.IDLE,
                        RecommendationStatus.SEARCHING,
                    )
            }
            val completed = output.value
            val status = completed.status
            InstrumentationRegistry.getInstrumentation().sendStatus(
                0,
                Bundle().apply { putString("recommendationOutcome", status.name) },
            )
            when (status) {
                RecommendationStatus.SELECTED -> {
                    assertTrue(
                        "Selected must carry a real place card",
                        completed.current?.card is RecommendationCard.Place,
                    )
                    assertTrue(hasResult())
                }
                RecommendationStatus.NO_PLACE, RecommendationStatus.DEFERRED -> {
                    assertNull("Non-selection must not invent a place", completed.current)
                    assertEquals(0, completed.count)
                    assertNull(completed.confirmation)
                    assertFalse(completed.canConfirmDestination)
                    assertFalse(hasResult())
                    compose.onNodeWithTag("recommendation-select").assertDoesNotExist()
                    compose.onNodeWithTag("recommendation-status").assertTextEquals(
                        context.getString(
                            if (status == RecommendationStatus.NO_PLACE) {
                                R.string.recommendation_no_place
                            } else {
                                R.string.recommendation_deferred
                            },
                        ),
                    )
                }
                else -> throw AssertionError(
                    "Request error is not a business decision: $status; " +
                        "UI=${taggedText("recommendation-status")}",
                )
            }
            return status
        } finally {
            scope.cancel()
        }
    }

    private fun requestGleoRecommendation(scenario: ActivityScenario<MainActivity>) {
        lateinit var launchIntent: Intent
        scenario.onActivity { launchIntent = it.intent }
        val dispatch = SystemClock.elapsedRealtimeNanos()
        try {
            context.startActivity(
                Intent(JourneyGleoAction.RECOMMEND_FUNCTION).setPackage(context.packageName)
                    .addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK,
                    ).putExtra("integrationDispatch", dispatch),
            )
            compose.waitUntil(10_000) {
                var delivered = false
                scenario.onActivity {
                    delivered = it.intent.getLongExtra("integrationDispatch", -1) == dispatch
                }
                delivered
            }
        } finally {
            // ActivityScenario는 원래 시작 Intent로 수명 이벤트를 추적한다.
            scenario.onActivity { it.intent = launchIntent }
        }
    }

    private fun assertPlaceTitleDisplayed(name: String) {
        val title = compose.onNodeWithTag("recommendation-title")
        if (!title.isDisplayed()) title.performScrollTo()
        title.assertIsDisplayed().assertTextEquals(name)
    }

    private fun assertSelectedMarker(
        scenario: ActivityScenario<MainActivity>,
        place: RecommendationPlace,
    ) {
        scenario.onActivity { activity ->
            val map = requireNotNull(findMap(activity.window.decorView))
            val marker = map.getMarkers().single { it.info == place.providerId }
            val expected = KNSDK.convertWGS84ToKATEC(place.point.longitude, place.point.latitude)
            assertEquals(expected.x, marker.coordinate.x.toDouble(), 0.2)
            assertEquals(expected.y, marker.coordinate.y.toDouble(), 0.2)
            assertEquals(10, marker.priority)
        }
    }

    private fun tapMarker(scenario: ActivityScenario<MainActivity>, id: String) {
        val screen = IntArray(2)
        scenario.onActivity { activity ->
            val map = requireNotNull(findMap(activity.window.decorView))
            val marker = map.getMarkers().single { it.info == id }
            val point: FloatPoint = map.katecToScreen(marker.coordinate)
            map.getLocationOnScreen(screen)
            screen[0] += point.x.toInt()
            screen[1] += point.y.toInt() - (12 * map.resources.displayMetrics.density).toInt()
        }
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        val now = SystemClock.uptimeMillis()
        listOf(android.view.MotionEvent.ACTION_DOWN, android.view.MotionEvent.ACTION_UP).forEach {
            val event = android.view.MotionEvent.obtain(
                now,
                now,
                it,
                screen[0].toFloat(),
                screen[1].toFloat(),
                0,
            )
            event.source = android.view.InputDevice.SOURCE_TOUCHSCREEN
            try {
                assertTrue(automation.injectInputEvent(event, true))
            } finally {
                event.recycle()
            }
        }
    }

    private fun findMap(view: View): KNMapView? = when (view) {
        is KNMapView -> view
        is ViewGroup -> (0 until view.childCount).firstNotNullOfOrNull {
            findMap(view.getChildAt(it))
        }
        else -> null
    }

    private fun click(tag: String) {
        waitFor(tag)
        val button = compose.onNodeWithTag(tag)
        if (!button.isDisplayed()) button.performScrollTo()
        button.performClick()
    }

    private fun setDestinationField(field: String, value: String) {
        compose.onNodeWithTag(
            "destination-$field",
        ).performSemanticsAction(SemanticsActions.SetText) {
            it(AnnotatedString(value))
        }
    }

    private fun hasResult() =
        compose.onAllNodesWithTag("recommendation-result").fetchSemanticsNodes().isNotEmpty()

    private fun taggedText(tag: String) = compose.onAllNodesWithTag(tag).fetchSemanticsNodes()
        .firstOrNull()?.config?.get(SemanticsProperties.Text)?.firstOrNull()?.text

    private fun waitFor(tag: String) {
        compose.waitUntil(45_000) {
            compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
        }
    }
}
