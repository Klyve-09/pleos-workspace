package dev.klyves.pleos.gildongi

import android.view.KeyEvent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.klyves.pleos.designsystem.theme.AstaSans
import dev.klyves.pleos.gildongi.ui.home.HomeScreen
import dev.klyves.pleos.gildongi.ui.home.HomeUiState
import dev.klyves.pleos.gildongi.ui.theme.GildongiTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HomeScreenTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun homeShowsJourneyAndRecommendationPanelsWithSharedHeadingTypography() {
        waitForHome()
        compose.onNodeWithTag("journey-context-panel").assertIsDisplayed()
        val recommendations = compose.onNodeWithTag("recommendation-panel")
        if (!recommendations.isDisplayed()) recommendations.performScrollTo()
        recommendations.assertIsDisplayed()
        compose.onNodeWithTag("recommendation-card").assertIsDisplayed()
        compose.onNodeWithTag("gildongi-a2ui-surface").assertIsDisplayed()
        saveA2uiScreenshot()
        compose.onNodeWithTag("about-button").assertIsDisplayed()
        compose.onNodeWithText(compose.activity.getString(R.string.app_name))
            .assertIsDisplayed().performSemanticsAction(
                SemanticsActions.GetTextLayoutResult,
            ) { getLayout ->
                val layouts = mutableListOf<TextLayoutResult>()
                assertTrue(getLayout(layouts))
                val style = layouts.single().layoutInput.style
                assertEquals(AstaSans, style.fontFamily)
                assertTrue(
                    "The screen heading must retain the vehicle text scale",
                    style.fontSize.value >= 48f,
                )
            }
    }

    @Test
    fun nextRecommendationChangesContentAndEachCardHasItsOwnSavedState() {
        waitForHome()
        val initialContent = recommendationContent()
        compose.onNodeWithTag("save-recommendation").assertIsNotSelected().performClick()
        compose.onNodeWithTag("save-recommendation").assertIsSelected()

        compose.onNodeWithTag("next-recommendation").performClick()
        assertNotEquals(
            "Next must display a different recommendation",
            initialContent,
            recommendationContent(),
        )
        compose.onNodeWithTag("save-recommendation").assertIsNotSelected().performClick()
        compose.onNodeWithTag("save-recommendation").assertIsSelected().performClick()
        compose.onNodeWithTag("save-recommendation").assertIsNotSelected()
    }

    @Test
    fun compactHomeKeepsRecommendationsAndTheirActionsReachableByScrolling() {
        waitForHome()
        val state =
            mutableStateOf(
                HomeUiState(
                    services = dev.klyves.pleos.gildongi.data.pleos.GildongiServiceState(
                        presentation = dev.klyves.pleos.gildongi.vehicle.VehiclePresentation.PARKED,
                    ),
                ),
            )
        // Replace the Activity view as in the design catalog's narrow-window test.
        // AndroidComposeTestRule.setContent cannot replace an Activity's existing content.
        compose.runOnUiThread {
            val view = ComposeView(compose.activity).apply {
                setContent {
                    GildongiTheme {
                        Box(Modifier.fillMaxSize()) {
                            Box(Modifier.requiredSize(628.dp, 855.dp)) {
                                HomeScreen(
                                    state = state.value,
                                    onAboutClick = {},
                                    onNextRecommendation = {
                                        state.value = state.value.copy(recommendationIndex = 1)
                                    },
                                    onSaveRecommendation = {
                                        state.value = state.value.copy(
                                            savedRecommendationIds = setOf(
                                                state.value.recommendation.id,
                                            ),
                                        )
                                    },
                                )
                            }
                        }
                    }
                }
            }
            compose.activity.setContentView(view)
        }

        compose.onNodeWithTag("journey-context-panel").assertIsDisplayed()
        compose.onNodeWithTag("recommendation-card").performScrollTo().assertIsDisplayed()
        val initialContent = recommendationContent()
        compose.onNodeWithTag("save-recommendation")
            .performScrollTo().assertIsDisplayed().assertIsNotSelected().performClick()
        compose.onNodeWithTag("save-recommendation").assertIsSelected()
        compose.onNodeWithTag("next-recommendation")
            .performScrollTo().assertIsDisplayed().performClick()
        assertNotEquals(initialContent, recommendationContent())
        compose.onNodeWithTag("save-recommendation")
            .performScrollTo().assertIsDisplayed().assertIsNotSelected()
        // Restore the normal Activity content after the constrained ComposeView fixture.
        compose.activityRule.scenario.recreate()
    }

    @Test
    fun systemBackReturnsFromAboutToTheSelectedRecommendation() {
        waitForHome()
        compose.onNodeWithTag("next-recommendation").performClick()
        val selectedContent = recommendationContent()
        compose.onNodeWithTag("about-button").performClick()
        waitForAbout()

        InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)

        waitForHome()
        assertEquals(selectedContent, recommendationContent())
    }

    @Test
    fun aboutAndHomeRecommendationStateSurviveActivityRecreation() {
        waitForHome()
        compose.onNodeWithTag("next-recommendation").performClick()
        compose.onNodeWithTag("save-recommendation").performClick()
        compose.onNodeWithTag("save-recommendation").assertIsSelected()
        val selectedContent = recommendationContent()
        compose.onNodeWithTag("about-button").performClick()
        waitForAbout()

        compose.activityRule.scenario.recreate()

        waitForAbout()
        compose.onNodeWithText(compose.activity.getString(R.string.close_notice))
            .assertIsDisplayed().performClick()
        waitForHome()
        assertEquals(selectedContent, recommendationContent())
        compose.onNodeWithTag("save-recommendation").assertIsSelected()
    }

    @Test
    fun injectedVoiceCommandClosesTheRecommendationCard() {
        org.junit.Assume.assumeTrue(
            InstrumentationRegistry.getArguments().getString("voiceAudio") == "true",
        )
        waitForHome()
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodesWithText(compose.activity.getString(R.string.voice_commands_ready))
                .fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("voice-command").performClick()
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodesWithText(compose.activity.getString(R.string.voice_listening))
                .fetchSemanticsNodes().isNotEmpty()
        }
        InstrumentationRegistry.getInstrumentation().sendStatus(
            0,
            android.os.Bundle().apply { putString("microphone", "READY") },
        )
        compose.waitUntil(timeoutMillis = 25_000) {
            compose.onAllNodesWithTag("dismissed-card").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("dismissed-card").assertIsDisplayed()
        compose.onNodeWithTag("recommendation-card").assertDoesNotExist()
        val result = compose.onNodeWithTag("recognized-speech").fetchSemanticsNode()
            .config[SemanticsProperties.Text].joinToString { it.text }
        InstrumentationRegistry.getInstrumentation().sendStatus(
            0,
            android.os.Bundle().apply { putString("finalTranscript", result) },
        )
    }

    private fun waitForHome() {
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodesWithTag("home-screen").fetchSemanticsNodes().isNotEmpty() &&
                compose.onAllNodesWithTag(
                    "journey-context-panel",
                ).fetchSemanticsNodes().isNotEmpty() &&
                compose.onAllNodes(isDialog()).fetchSemanticsNodes().isEmpty()
        }
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodesWithTag("recommendation-card").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("home-screen").assertIsDisplayed()
    }

    private fun waitForAbout() {
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodesWithTag("about-dialog").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("about-dialog").assertIsDisplayed()
        compose.onAllNodes(isDialog()).assertCountEquals(1)
        compose.onNodeWithTag("home-screen").assertExists()
    }

    private fun recommendationContent(): List<String> {
        compose.waitForIdle()
        val content = compose.onAllNodes(
            hasAnyAncestor(hasTestTag("recommendation-card")) and
                SemanticsMatcher.keyIsDefined(SemanticsProperties.Text),
            useUnmergedTree = true,
        ).fetchSemanticsNodes().flatMap { node ->
            node.config[SemanticsProperties.Text].map { it.text }
        }
        assertTrue("A recommendation must have readable content", content.isNotEmpty())
        return content
    }

    private fun saveA2uiScreenshot() {
        val bitmap = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()
        java.io.File(compose.activity.filesDir, "a2ui-home.png").outputStream().use {
            bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
        }
        bitmap.recycle()
    }
    companion object {
        @JvmStatic
        @BeforeClass
        fun allowVehicleTestData() {
            val instrumentation = InstrumentationRegistry.getInstrumentation()
            for (permission in listOf(
                "android.car.permission.CAR_SPEED",
                "android.car.permission.CAR_ENERGY",
            )) {
                instrumentation.uiAutomation.grantRuntimePermission(
                    instrumentation.targetContext.packageName,
                    permission,
                )
            }
        }
    }
}
