package dev.klyves.pleos.gildongi

import android.content.Intent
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
import kotlinx.coroutines.flow.StateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Opt-in verification with a real Park/0 and stationary GPS fixture, and demo API settings. */
@RunWith(AndroidJUnit4::class)
class RecommendationIntegrationTest {
    @get:Rule val compose = createEmptyComposeRule()
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun travelSearchShowsVerifiedCafeAndReadsIt() = withJourney("군산으로 여행 중") { _, scenario ->
        search("CAFE")
        lateinit var services: StateFlow<GildongiServiceState>
        scenario.onActivity {
            services = it.serviceState
            assertEquals(PlaybackPhase.STOPPED, services.value.playback.phase)
        }
        waitFor("recommendation-read")
        val read = compose.onNodeWithTag("recommendation-read")
        if (!read.isDisplayed()) read.performScrollTo()
        read.performClick()
        compose.waitUntil(10_000) {
            services.value.playback.phase == PlaybackPhase.COMPLETE
        }
        context.startActivity(journeyIntent("새로운 여행 중"))
        compose.waitUntil(10_000) {
            taggedText("journey-title") == "새로운 여행 중" && !hasResult()
        }
    }

    @Test
    fun travelAttractionSupportsParkedCardsWithOptionalRemotePhotos() = withJourney(
        "군산으로 여행 중",
    ) { _, scenario ->
        search("ATTRACTION")
        scenario.onActivity { activity ->
            val selected = (
                activity.recommendationOutput.value.current?.card
                    as RecommendationCard.Place
                ).place.place
            context.cacheDir.resolve("selected-photo-place.json").writeText(
                org.json.JSONObject().put("name", selected.name).put("address", selected.address)
                    .put("latitude", selected.point.latitude)
                    .put("longitude", selected.point.longitude).toString(),
            )
        }
        val photo = compose.onNodeWithTag("recommendation-place-photo")
        compose.onNodeWithTag("recommendation-a2ui").assertExists()
        if (InstrumentationRegistry.getArguments().getString("tourPhoto") == "true") {
            compose.onNodeWithText(
                context.getString(R.string.recommendation_tour_source),
            ).assertExists()
            waitFor("recommendation-place-photo")
            if (!photo.isDisplayed()) photo.performScrollTo()
        }
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val screen = instrumentation.uiAutomation.takeScreenshot()
        context.cacheDir.resolve("step4-place-photo.png").outputStream().use {
            screen.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
        }
        screen.recycle()
        click("recommendation-save")
        waitFor("recommendation-saved")
        clickOption("recommendation-show-checklist")
        compose.waitUntil(10_000) {
            taggedText("recommendation-title") ==
                context.getString(R.string.recommendation_saved_places)
        }
        photo.assertDoesNotExist()
        click("recommendation-next")
        waitFor("recommendation-saved")
        scenario.recreate()
        waitFor("recommendation-saved")
        waitFor("recommendation-saved")
        if (InstrumentationRegistry.getArguments().getString("vehicleTransitions") == "true") {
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

    @Test
    fun shortBreakUsesClaudeBeforeKakaoAndJev() = withJourney("군산으로 여행 중") { _, _ ->
        search("SHORT_BREAK")
    }

    @Test
    fun parkedTravelHomeButtonShowsAPlace() = withJourney("군산으로 여행 중") { _, scenario ->
        search("CONTEXTUAL")
        val result = selectedRecommendation(scenario)
        assertFalse(result.category.commute)
        assertPlaceTitleDisplayed(result.place.name)
        capture("parked-travel-recommendation.png")
    }

    @Test
    fun parkedCommuteHomeButtonShowsAPlaceAndKeepsGuidance() = withJourney(
        "군산으로 출근 중",
    ) { trip, scenario ->
        click("choose-destination")
        click("destination-gunsan")
        click("confirm-destination")
        awaitCommuteGuidance(trip)
        val confirmed = trip.value.snapshot.navigation
        compose.onNodeWithTag("navigation-destination").assertTextContains("군산시청")

        search("CONTEXTUAL")
        val result = selectedRecommendation(scenario)
        assertTrue(result.category.commute && result.detour != null)
        assertPlaceTitleDisplayed(result.place.name)
        val current = trip.value.snapshot.navigation
        assertTrue(current.guiding)
        assertEquals(confirmed.destination, current.destination)
        assertEquals(confirmed.routeRevision, current.routeRevision)
        capture("parked-commute-recommendation.png")
    }

    @Test
    fun contextualRecommendationUsesTheGleoSituation() {
        val lodging = InstrumentationRegistry.getArguments().getString("contextKind") == "lodging"
        val situation = if (lodging) "가족과 군산으로 1박 2일 여행 중" else "서울 전시를 보러 여행 중"
        withJourney(situation) { _, scenario ->
            compose.onNodeWithTag("journey-title").assertTextContains(situation)
            search("CONTEXTUAL")
            val place = selectedPlace(scenario)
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
                waitFor("recommendation-place-photo")
            }
            val title = compose.onNodeWithTag("recommendation-title")
            if (!title.isDisplayed()) title.performScrollTo()
            capture("contextual-tour-card.png")
        }
    }

    @Test
    fun travelEventDisplaysTourApiDatesAndSource() = withJourney("행사를 찾아 여행 중") { _, scenario ->
        search("EVENT")
        val event = requireNotNull(selectedPlace(scenario).tour?.event)
        compose.onNodeWithText(event.start.toString(), substring = true).assertExists()
        compose.onNodeWithText(
            context.getString(R.string.recommendation_tour_source),
        ).assertExists()
        compose.onNodeWithTag("recommendation-a2ui").assertExists()
        if (InstrumentationRegistry.getArguments().getString("tourPhoto") == "true") {
            waitFor("recommendation-place-photo")
            val photo = compose.onNodeWithTag("recommendation-place-photo")
            if (!photo.isDisplayed()) photo.performScrollTo()
            compose.onNodeWithTag("recommendation-photo-credit").assertExists()
        }
        capture("tour-event-card.png")
    }

    @Test
    fun travelLodgingDisplaysTourApiSource() = withJourney("숙박을 찾아 여행 중") { _, scenario ->
        search("LODGING")
        val place = selectedPlace(scenario)
        assertEquals(TourContentType.LODGING, place.tour?.type)
        assertTrue(place.address.isNotBlank())
        compose.onNodeWithText(
            context.getString(R.string.recommendation_tour_source),
        ).assertExists()
        if (InstrumentationRegistry.getArguments().getString("tourDetails") == "true") {
            val checkIn = context.getString(R.string.recommendation_lodging_check_in, "").trim()
            compose.waitUntil(6_000) {
                compose.onAllNodesWithText(
                    checkIn,
                    substring = true,
                ).fetchSemanticsNodes().isNotEmpty()
            }
        }
        val title = compose.onNodeWithTag("recommendation-title")
        if (!title.isDisplayed()) title.performScrollTo()
        capture("tour-lodging-card.png")
    }

    @Test
    fun networkRecoveryDoesNotReplayAnInterruptedRecommendation() = withJourney(
        "군산으로 여행 중",
    ) { trip, scenario ->
        val kind = InstrumentationRegistry.getArguments().getString("interruptedSearch")
        assumeTrue(kind in setOf("CAFE", "SHORT_BREAK"))
        click("recommendation-options")
        Log.i("GildongiMapCheck", "delay-search")
        SystemClock.sleep(1_000)
        click("recommendation-search-$kind")
        lateinit var output: StateFlow<RecommendationOutput>
        scenario.onActivity { output = it.recommendationOutput }
        assertEquals(RecommendationStatus.SEARCHING, output.value.status)
        Log.i("GildongiMapCheck", "disconnect-search")
        val interruptedAt = SystemClock.elapsedRealtime()
        compose.waitUntil(12_000) { output.value.status != RecommendationStatus.SEARCHING }
        assertFalse(hasResult())
        assertEquals(TripMotion.PARKED, trip.value.snapshot.motion)
        compose.onNodeWithTag("native-navigation-map").assertExists()
        Log.i(
            "GildongiMapCheck",
            "restore-search ms=${SystemClock.elapsedRealtime() - interruptedAt}",
        )
        SystemClock.sleep(4_000)
        assertFalse(hasResult())
        assertFalse(trip.value.snapshot.navigation.guiding)
    }

    @Test
    fun travelCardAndNativePinSelectEachOtherBeforeGuidance() = withJourney(
        "군산으로 여행 중",
    ) { trip, scenario ->
        search("RESTAURANT")
        val restaurant = selectedPlace(scenario)
        val restaurantId = requireNotNull(restaurant.providerId)
        checkMarker(scenario, restaurant, selected = true)
        click("recommendation-show-on-map")
        click("recommendation-save")
        clickOption("recommendation-show-checklist")
        compose.waitUntil(5_000) {
            taggedText("recommendation-title") ==
                context.getString(R.string.recommendation_saved_places)
        }
        checkMarker(scenario, restaurant, selected = false)
        click("recommendation-next")
        compose.waitUntil(5_000) { taggedText("recommendation-title") == restaurant.name }
        checkMarker(scenario, restaurant, selected = true)
        click("recommendation-next")
        tapMarker(scenario, restaurantId)
        compose.waitUntil(5_000) { taggedText("recommendation-title") == restaurant.name }
        checkMarker(scenario, restaurant, selected = true)
        tapMarker(scenario, restaurantId)
        assertEquals(restaurant.name, taggedText("recommendation-title"))
        assertFalse(trip.value.snapshot.navigation.guiding)
        capture("step5-card-and-pin.png")
        click("recommendation-select")
        waitFor("recommended-destination-dialog")
        assertEquals(restaurant.name, taggedText("recommended-destination-name"))
        assertFalse(trip.value.snapshot.navigation.guiding)
        capture("step5-confirmation.png")
        if (InstrumentationRegistry.getArguments().getString("vehicleTransitions") == "true") {
            Log.i("GildongiMapCheck", "signal-wait")
            waitFor("restricted-home")
            compose.onNodeWithTag("recommended-destination-dialog").assertDoesNotExist()
            scenario.onActivity { assertTrue(hostMarkers(it.window.decorView).isEmpty()) }
            Log.i("GildongiMapCheck", "park")
            compose.waitUntil(15_000) { taggedText("recommendation-title") == restaurant.name }
            waitFor("recommendation-select")
            compose.onNodeWithTag("recommended-destination-dialog").assertDoesNotExist()
            click("recommendation-select")
        }
        if (InstrumentationRegistry.getArguments().getString("cancelRouting") == "true") {
            Log.i("GildongiMapCheck", "delay-route")
            // The host applies emulator network latency before the confirmed request.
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
        assertEquals(restaurant.name, destination.name)
        assertEquals(restaurant.approach.latitude, destination.latitude, 0.0)
        assertEquals(restaurant.approach.longitude, destination.longitude, 0.0)
        waitFor("navigation-metrics")
        capture("step5-guidance.png")
    }

    @Test
    fun commuteParkingLeavesTheConfirmedRouteActive() = withJourney("안양으로 출근 중") { trip, _ ->
        startCommuteGuidance(trip)
        val revision = requireNotNull(trip.value.snapshot.navigation.routeRevision)
        search("PARKING")
        assertTrue(trip.value.snapshot.navigation.guiding)
        assertEquals(revision, trip.value.snapshot.navigation.routeRevision)
        compose.onNodeWithTag("navigation-destination").assertTextContains("안양시청")
        compose.onNodeWithTag("recommendation-read").assertDoesNotExist()
        click("recommendation-select")
        click("cancel-recommended-destination")
        assertEquals(revision, trip.value.snapshot.navigation.routeRevision)
        clickOption("recommendation-show-summary")
        compose.waitUntil(10_000) { taggedText("recommendation-title") == "안양시청" }
        click("recommendation-next")
        waitFor("recommendation-select")
        val parkingName = taggedText("recommendation-title")
        click("recommendation-select")
        assertEquals(parkingName, taggedText("recommended-destination-name"))
        click("confirm-recommended-destination")
        compose.waitUntil(35_000) {
            val state = trip.value.snapshot.navigation
            state.guiding &&
                state.routeRevision != revision &&
                state.destination?.name == parkingName
        }
    }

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
                // Exercise the real SDK observer without changing the active route or guide volume.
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
            // ActivityScenario only tracks lifecycle events that match its launch Intent.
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

    private fun search(kind: String) {
        val tag = "recommendation-search-$kind"
        if (kind == "CONTEXTUAL") click(tag) else clickOption(tag)
        val searching = context.getString(R.string.recommendation_searching)
        compose.waitUntil(15_000) {
            hasResult() ||
                taggedText("recommendation-status")?.let { it != searching } == true
        }
        assertTrue(
            "Recommendation ended with status ${taggedText("recommendation-status")}",
            hasResult(),
        )
    }

    private fun clickOption(tag: String) {
        click("recommendation-options")
        click(tag)
    }

    private fun selectedPlace(scenario: ActivityScenario<MainActivity>): RecommendationPlace =
        selectedRecommendation(scenario).place

    private fun selectedRecommendation(scenario: ActivityScenario<MainActivity>): VerifiedPlace {
        lateinit var place: VerifiedPlace
        scenario.onActivity {
            val card = it.recommendationOutput.value.current?.card as RecommendationCard.Place
            place = card.place
        }
        return place
    }

    private fun assertPlaceTitleDisplayed(name: String) {
        val title = compose.onNodeWithTag("recommendation-title")
        if (!title.isDisplayed()) title.performScrollTo()
        title.assertIsDisplayed().assertTextEquals(name)
    }

    private fun checkMarker(
        scenario: ActivityScenario<MainActivity>,
        place: RecommendationPlace,
        selected: Boolean,
    ) {
        scenario.onActivity { activity ->
            val marker = hostMarkers(activity.window.decorView).single {
                it.info == place.providerId
            }
            val expected = KNSDK.convertWGS84ToKATEC(place.point.longitude, place.point.latitude)
            assertEquals(expected.x, marker.coordinate.x.toDouble(), 0.2)
            assertEquals(expected.y, marker.coordinate.y.toDouble(), 0.2)
            assertEquals(selected, marker.priority == 10)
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

    private fun hostMarkers(root: View) = findMap(root)?.getMarkers().orEmpty()
        .filter { (it.info as? String)?.startsWith("kakao:") == true }

    private fun capture(fileName: String) {
        val screenshot = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()
        context.cacheDir.resolve(fileName).outputStream().use {
            screenshot.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
        }
        screenshot.recycle()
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
