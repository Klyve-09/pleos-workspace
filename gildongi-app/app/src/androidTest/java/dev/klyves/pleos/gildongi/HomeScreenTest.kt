package dev.klyves.pleos.gildongi

import android.content.Intent
import android.view.KeyEvent
import android.view.ViewGroup
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.klyves.pleos.designsystem.theme.AstaSans
import dev.klyves.pleos.gildongi.integration.gleo.JourneyGleoAction
import dev.klyves.pleos.gildongi.journey.FileRecentJourneyStore
import kotlin.math.roundToInt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Uses the real home, a Gleo journey Intent, and the emulator's Park/0 inputs. */
@RunWith(AndroidJUnit4::class)
class HomeScreenTest {
    @get:Rule val compose = createEmptyComposeRule()
    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    private val context get() = instrumentation.targetContext
    private val journeyText = "군산으로 여행 중"
    private val titleInHeader = hasTestTag("journey-title") and
        hasAnyAncestor(hasTestTag("home-header"))

    @Test
    fun parkedActiveJourneyShowsVehicleStatusAndSmallerRecommendationPanel() = withActiveJourney {
        val title = compose.onNode(titleInHeader)
        val status = compose.onNode(
            hasTestTag("vehicle-status") and hasAnyAncestor(hasTestTag("home-header")),
        ).assertIsDisplayed()
        val more = compose.onNodeWithTag("home-options").assertIsDisplayed()
        assertTrue(title.getUnclippedBoundsInRoot().right <= status.getUnclippedBoundsInRoot().left)
        assertTrue(status.getUnclippedBoundsInRoot().right <= more.getUnclippedBoundsInRoot().left)
        title.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { getLayout ->
            val layouts = mutableListOf<TextLayoutResult>()
            assertTrue(getLayout(layouts))
            val layout = layouts.single()
            assertEquals(AstaSans, layout.layoutInput.style.fontFamily)
            assertTrue(
                "The journey heading must be at least 64 sp",
                layout.layoutInput.style.fontSize.value >= 64f,
            )
            assertFalse("The journey heading must fit", layout.hasVisualOverflow)
        }

        val journey = compose.onNodeWithTag("journey-context-panel")
            .assertIsDisplayed().getUnclippedBoundsInRoot()
        val recommendations = compose.onNodeWithTag("recommendation-panel")
            .assertIsDisplayed().getUnclippedBoundsInRoot()
        assertTrue(
            "Recommendation panel must sit to the right of the map panel",
            recommendations.left > journey.right,
        )
        assertTrue(
            "Recommendation panel must be narrower than the map panel",
            recommendations.right - recommendations.left < journey.right - journey.left,
        )
        assertTrue(
            "Recommendation panel must be inset vertically",
            recommendations.top > journey.top && recommendations.bottom < journey.bottom,
        )
        compose.onNodeWithTag("recommendation-search-CONTEXTUAL")
            .assertIsDisplayed().assertHeightIsAtLeast(100.dp)
        compose.onNodeWithTag("recommendation-search-CAFE").assertDoesNotExist()
        compose.onNodeWithTag("read-vehicle").assertDoesNotExist()
    }

    @Test
    fun compactActiveJourneyStacksStatusAndKeepsRecommendationOptionsReachable() =
        withActiveJourney { scenario ->
            scenario.onActivity { activity ->
                // Constrain the existing Compose view and keep the real app providers and state.
                val content = activity.findViewById<ViewGroup>(android.R.id.content).getChildAt(0)
                val density = activity.resources.displayMetrics.density
                content.layoutParams = content.layoutParams.apply {
                    width = (628 * density).roundToInt()
                    height = (855 * density).roundToInt()
                }
            }
            val header = compose.onNodeWithTag("home-header").getUnclippedBoundsInRoot()
            val status = compose.onNodeWithTag(
                "vehicle-status",
            ).assertIsDisplayed().getUnclippedBoundsInRoot()
            assertTrue("The status must sit below the compact header", status.top >= header.bottom)
            compose.onNode(titleInHeader).assertIsDisplayed()
            val journey = compose.onNodeWithTag("journey-context-panel")
                .assertIsDisplayed().getUnclippedBoundsInRoot()
            val recommendations = compose.onNodeWithTag(
                "recommendation-panel",
            ).getUnclippedBoundsInRoot()
            assertTrue(
                "The panels must stack in the compact home",
                recommendations.top > journey.bottom,
            )
            compose.onNodeWithTag(
                "recommendation-search-CONTEXTUAL",
            ).performScrollTo().assertIsDisplayed()
            compose.onNodeWithTag("recommendation-search-CAFE").assertDoesNotExist()
            compose.onNodeWithTag(
                "recommendation-options",
            ).performScrollTo().assertIsDisplayed().performClick()
            compose.onNode(
                hasTestTag("recommendation-search-CAFE") and
                    hasAnyAncestor(hasTestTag("recommendation-options-dialog")),
            ).performScrollTo().assertIsDisplayed()
        }

    @Test
    fun systemBackFromAboutReturnsToTheActiveJourney() = withActiveJourney {
        openAbout()
        instrumentation.sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
        waitForParkedHome()
    }

    @Test
    fun aboutAndActiveJourneySurviveActivityRecreation() = withActiveJourney { scenario ->
        openAbout()
        scenario.recreate()

        waitForAbout()
        compose.onNodeWithText(context.getString(R.string.close_notice))
            .assertIsDisplayed().performClick()
        waitForParkedHome()
    }

    private fun withActiveJourney(check: (ActivityScenario<MainActivity>) -> Unit) {
        val recentFile = context.filesDir.resolve(FileRecentJourneyStore.FILE_NAME)
        val backup = recentFile.takeIf { it.exists() }?.readBytes()
        try {
            val intent = Intent(context.packageName + "." + JourneyGleoAction.FUNCTION)
                .setPackage(context.packageName)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                .putExtra("situationText", journeyText)
            ActivityScenario.launch<MainActivity>(intent).use { scenario ->
                waitForParkedHome()
                check(scenario)
            }
        } finally {
            if (backup == null) recentFile.delete() else recentFile.writeBytes(backup)
        }
    }

    private fun waitForParkedHome() {
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodesWithTag("home-options").fetchSemanticsNodes().isNotEmpty() &&
                compose.onAllNodes(titleInHeader).fetchSemanticsNodes().isNotEmpty() &&
                compose.onAllNodes(isDialog()).fetchSemanticsNodes().isEmpty()
        }
        compose.onNode(titleInHeader).assertIsDisplayed().assertTextEquals(journeyText)
    }

    private fun openAbout() {
        compose.onNodeWithTag("home-options").performClick()
        compose.onNodeWithTag("read-vehicle").assertIsDisplayed()
        compose.onNodeWithTag("about-button").performClick()
        waitForAbout()
    }

    private fun waitForAbout() {
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodesWithTag("about-dialog").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("about-dialog").assertIsDisplayed()
        compose.onAllNodes(isDialog()).assertCountEquals(1)
        compose.onNodeWithTag("home-screen").assertExists()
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
