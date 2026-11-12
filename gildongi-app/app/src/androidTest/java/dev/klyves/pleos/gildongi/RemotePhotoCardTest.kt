package dev.klyves.pleos.gildongi

import android.content.Intent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.klyves.pleos.gildongi.agent.contract.GildongiJourneySession
import dev.klyves.pleos.gildongi.agent.contract.PlacePoint
import dev.klyves.pleos.gildongi.agent.contract.PlaceRequest
import dev.klyves.pleos.gildongi.agent.contract.RecommendationPlace
import dev.klyves.pleos.gildongi.agent.contract.RoadEstimate
import dev.klyves.pleos.gildongi.agent.contract.VerifiedPlace
import dev.klyves.pleos.gildongi.app.di.GildongiCoilPhotoImages
import dev.klyves.pleos.gildongi.app.di.GildongiPlaceContentAdapter
import dev.klyves.pleos.gildongi.data.network.RecommendationHttp
import dev.klyves.pleos.gildongi.data.photo.PlacePhotoProvider
import dev.klyves.pleos.gildongi.data.place.tour.TourApi
import dev.klyves.pleos.gildongi.output.recommendation.RecommendationCard
import dev.klyves.pleos.gildongi.output.recommendation.RecommendationCardEntry
import dev.klyves.pleos.gildongi.output.recommendation.RecommendationOutput
import dev.klyves.pleos.gildongi.ui.composition.LocalGildongiPhotoImages
import dev.klyves.pleos.gildongi.ui.recommendation.GildongiResultCard
import dev.klyves.pleos.gildongi.ui.theme.GildongiTheme
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean
import okhttp3.OkHttpClient
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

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

    @Test
    fun actualNetworkPhotoIsShownInA2uiAndRemovedOnCardChange() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("livePhotos") == "true")
        val current = mutableStateOf(original)
        withCard {
            GildongiTheme {
                GildongiResultCard(current.value, RecommendationOutput(), { _, _, _ ->
                }, GildongiPlaceContentAdapter(context))
            }
        }.use {
            compose.onNodeWithTag("recommendation-title").assertTextContains(place.name)
            compose.waitUntil(15_000) {
                compose.onAllNodesWithTag("recommendation-place-photo")
                    .fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithTag("recommendation-a2ui").assertExists()
            compose.onNodeWithTag("recommendation-place-photo").assertIsDisplayed()
            compose.onNodeWithTag("recommendation-photo-credit").assertExists()
            val screen = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()
            context.cacheDir.resolve(
                if (museum) "tour-place-photo.png" else "remote-place-photo.png",
            ).outputStream().use { output ->
                screen.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, output)
            }
            screen.recycle()
            compose.runOnIdle { current.value = summary() }
            compose.onNodeWithTag("recommendation-place-photo").assertDoesNotExist()
            compose.onNodeWithTag("recommendation-photo-credit").assertDoesNotExist()
        }
    }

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
        val current = mutableStateOf(original)
        withCard {
            GildongiTheme {
                GildongiResultCard(current.value, RecommendationOutput(), { _, _, _ ->
                }, GildongiPlaceContentAdapter(provider, TourApi()))
            }
        }.use {
            compose.waitUntil(3_000) { started.get() }
            compose.runOnIdle { current.value = summary() }
            compose.waitUntil(3_000) { cancelled.get() }
            compose.onNodeWithTag("recommendation-place-photo").assertDoesNotExist()
            compose.onNodeWithTag("recommendation-title").assertTextContains("Summary")
            assertTrue(cancelled.get())
        }
    }

    private fun summary() = original.copy(
        id = 2,
        card = RecommendationCard.Summary("Summary", 1_000, 60, null),
    )

    private fun withCard(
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
                            LocalGildongiPhotoImages provides GildongiCoilPhotoImages,
                        ) { content() }
                    }
                },
            )
        }
        return scenario
    }
}
