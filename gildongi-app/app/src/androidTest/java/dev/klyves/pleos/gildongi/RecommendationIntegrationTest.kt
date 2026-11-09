package dev.klyves.pleos.gildongi

import android.content.Intent
import android.util.Log
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.AnnotatedString
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.klyves.pleos.gildongi.journey.TripConflict
import dev.klyves.pleos.gildongi.journey.TripContextEngine
import dev.klyves.pleos.gildongi.journey.TripMotion
import dev.klyves.pleos.gildongi.journey.TripSignal
import dev.klyves.pleos.gildongi.recommendation.PlacePoint
import dev.klyves.pleos.gildongi.recommendation.RecommendationCard
import dev.klyves.pleos.vehicle.SignalStatus
import kotlinx.coroutines.flow.StateFlow
import org.junit.Assert.assertEquals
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
    fun travelSearchShowsVerifiedCafeAndReadsIt() = withJourney("군산으로 여행 중") { _, _ ->
        search("CAFE")
        compose.onNodeWithTag("recommendation-place-photo").assertDoesNotExist()
        waitFor("recommendation-read")
        val read = compose.onNodeWithTag("recommendation-read")
        if (!read.isDisplayed()) read.performScrollTo()
        read.performClick()
        compose.waitUntil(10_000) {
            taggedText("speech-status") == context.getString(R.string.voice_complete)
        }
        context.startActivity(journeyIntent("새로운 여행 중"))
        compose.waitUntil(10_000) {
            taggedText("journey-title") == "새로운 여행 중" && !hasResult()
        }
    }

    @Test
    fun travelAttractionDisplaysItsPhotoAndSupportsParkedCardActions() = withJourney(
        "군산으로 여행 중",
    ) { _, scenario ->
        search("ATTRACTION")
        val photo = compose.onNodeWithTag("recommendation-place-photo")
        scenario.onActivity {
            val card = it.recommendationOutput.value.current?.card as? RecommendationCard.Place
            val place = requireNotNull(card).place.place
            assertTrue(
                "No photo match for ${place.name}, ${place.address}, ${place.point}",
                dev.klyves.pleos.gildongi.ui.cards.RecommendationPhoto.forPlace(place) != null,
            )
        }
        waitFor("recommendation-place-photo")
        compose.onNodeWithTag("recommendation-a2ui").assertExists()
        if (!photo.isDisplayed()) photo.performScrollTo()
        photo.assertIsDisplayed()
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val screen = instrumentation.uiAutomation.takeScreenshot()
        context.cacheDir.resolve("step4-place-photo.png").outputStream().use {
            screen.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
        }
        screen.recycle()
        click("recommendation-select")
        waitFor("recommendation-selected")
        click("recommendation-save")
        waitFor("recommendation-saved")
        click("recommendation-show-checklist")
        compose.waitUntil(10_000) {
            taggedText("recommendation-title") ==
                context.getString(R.string.recommendation_saved_places)
        }
        photo.assertDoesNotExist()
        click("recommendation-next")
        waitFor("recommendation-place-photo")
        scenario.recreate()
        waitFor("recommendation-place-photo")
        waitFor("recommendation-saved")
        if (InstrumentationRegistry.getArguments().getString("vehicleTransitions") == "true") {
            Log.i("GildongiPhotoCheck", "signal-wait")
            waitFor("restricted-home")
            photo.assertDoesNotExist()
            compose.onNodeWithTag("recommendation-save").assertDoesNotExist()
            Log.i("GildongiPhotoCheck", "park")
            waitFor("recommendation-place-photo")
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
    fun commuteParkingLeavesTheConfirmedRouteActive() = withJourney("안양으로 출근 중") { trip, _ ->
        val choose = compose.onNodeWithTag("choose-destination")
        if (!choose.isDisplayed()) choose.performScrollTo()
        choose.performClick()
        setDestinationField("name", "안양시청")
        setDestinationField("latitude", "37.394268")
        setDestinationField("longitude", "126.956852")
        compose.onNodeWithTag("confirm-destination").performClick()
        compose.waitUntil(45_000) {
            val current = trip.value.snapshot
            current.routeProgress != null &&
                !current.vehicleGps.blocksRouteDecisions &&
                current.quality[TripSignal.LOCATION] == SignalStatus.AVAILABLE
        }
        val revision = requireNotNull(trip.value.snapshot.navigation.routeRevision)
        search("PARKING")
        assertTrue(trip.value.snapshot.navigation.guiding)
        assertEquals(revision, trip.value.snapshot.navigation.routeRevision)
        compose.onNodeWithTag("navigation-destination").assertTextContains("안양시청")
        compose.onNodeWithTag("recommendation-read").assertDoesNotExist()
        click("recommendation-show-summary")
        compose.waitUntil(10_000) { taggedText("recommendation-title") == "안양시청" }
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
        waitFor(tag)
        val button = compose.onNodeWithTag(tag)
        if (!button.isDisplayed()) button.performScrollTo()
        button.performClick()
        val searching = context.getString(R.string.recommendation_searching)
        compose.waitUntil(15_000) {
            hasResult() || taggedText("recommendation-status")?.let { it != searching } == true
        }
        assertTrue(
            "Recommendation ended with status ${taggedText("recommendation-status")}",
            hasResult(),
        )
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
