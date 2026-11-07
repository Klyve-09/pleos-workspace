package dev.klyves.pleos.gildongi

import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Runs against real Pleos fixes and Kakao routes; the emulator fixture owns GPS and Park inputs. */
@RunWith(AndroidJUnit4::class)
class NavigationIntegrationTest {
    @get:Rule val compose = createEmptyComposeRule()
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun confirmedDestinationStartsGuidanceAndNewGleoContextClearsOnlyTheRoute() {
        ActivityScenario.launch<MainActivity>(
            Intent(context.packageName + ".OPEN_JOURNEY_CONTEXT")
                .setPackage(context.packageName)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                .putExtra("situationText", "여행 중"),
        ).use { scenario ->
            waitFor("native-navigation-map")
            val choose = compose.onNodeWithTag("choose-destination")
            if (!choose.isDisplayed()) choose.performScrollTo()
            choose.assertIsEnabled().performClick()
            compose.onNodeWithTag("destination-seoul").performClick()
            compose.onNodeWithTag("confirm-destination").assertIsEnabled().performClick()
            waitFor("navigation-metrics")
            val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
            automation.takeScreenshot()?.let { bitmap ->
                val imageFile = context.getExternalFilesDir(null)?.resolve("navigation-guiding.png")
                imageFile?.outputStream()?.use {
                    bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
                }
                bitmap.recycle()
            }
            compose.onNodeWithTag("navigation-destination").assertTextContains("서울역")
            val stop = compose.onNodeWithTag("stop-navigation")
            if (!stop.isDisplayed()) stop.performScrollTo()
            stop.assertIsDisplayed()
            context.startActivity(
                Intent(
                    context.packageName + ".OPEN_JOURNEY_CONTEXT",
                ).setPackage(context.packageName)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    .putExtra("situationText", "안양으로 출근중"),
            )
            compose.waitUntil(15_000) {
                compose.onAllNodesWithTag("navigation-destination").fetchSemanticsNodes().isEmpty()
            }
            compose.onNodeWithTag("native-navigation-map").assertExists()
            compose.onNodeWithTag("journey-title").assertTextContains("안양으로 출근중")
            compose.onNodeWithTag("recommendation-card").assertDoesNotExist()
            compose.onNodeWithTag("navigation-metrics").assertDoesNotExist()
            // Keep the same Intent filter so ActivityScenario tracks real lifecycle events
            // after singleTop Gleo delivery; extras do not participate in filter matching.
            scenario.recreate()
            waitFor("native-navigation-map")
            compose.onNodeWithTag("navigation-metrics").assertDoesNotExist()
            compose.onNodeWithTag("journey-title").assertTextContains("안양으로 출근중")
        }
    }

    private fun waitFor(tag: String) {
        compose.waitUntil(60_000) {
            compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
        }
    }
}
