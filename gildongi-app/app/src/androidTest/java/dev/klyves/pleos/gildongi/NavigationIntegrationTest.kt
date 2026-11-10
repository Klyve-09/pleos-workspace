package dev.klyves.pleos.gildongi

import android.content.Intent
import android.view.View
import android.view.ViewGroup
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.kakaomobility.knsdk.map.knmapview.KNMapView
import kotlin.math.abs
import org.junit.Assert.assertTrue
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
            val choose = compose.onNode(
                hasTestTag("choose-destination") and hasAnyAncestor(hasTestTag("journey-map")),
            )
            if (!choose.isDisplayed()) choose.performScrollTo()
            assertMapCamera(scenario, tilt = 0f, zoom = 0.5f)
            choose.assertIsDisplayed().assertIsEnabled().assertHeightIsAtLeast(100.dp)
            val map = compose.onNodeWithTag("native-navigation-map").getUnclippedBoundsInRoot()
            val button = choose.getUnclippedBoundsInRoot()
            assertTrue(button.left >= map.left && button.right <= map.right)
            assertTrue(
                button.top >= map.top + (map.bottom - map.top) * .5f && button.bottom <= map.bottom,
            )
            choose.performTouchInput { click() }
            compose.onNodeWithTag("destination-seoul")
                .assertHeightIsAtLeast(100.dp).performClick()
            compose.onNodeWithTag("confirm-destination").assertIsEnabled().performClick()
            waitFor("navigation-metrics")
            compose.onNode(
                hasTestTag("navigation-metrics") and
                    hasAnyAncestor(hasTestTag("map-info-overlay")),
            ).assertIsDisplayed()
            assertMapCamera(scenario, tilt = 25f, zoom = 3f)
            val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
            automation.takeScreenshot()?.let { bitmap ->
                val imageFile = context.getExternalFilesDir(null)?.resolve("navigation-guiding.png")
                imageFile?.outputStream()?.use {
                    bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
                }
                bitmap.recycle()
            }
            compose.onNodeWithTag("navigation-destination").assertTextContains("서울역")
            val options = compose.onNodeWithTag("navigation-options")
            if (!options.isDisplayed()) options.performScrollTo()
            options.performClick()
            val overview = compose.onNodeWithTag("navigation-overview")
            if (!overview.isDisplayed()) overview.performScrollTo()
            overview.performClick()
            assertMapCamera(scenario, tilt = 0f)

            options.performClick()
            val follow = compose.onNodeWithTag("navigation-follow")
            if (!follow.isDisplayed()) follow.performScrollTo()
            follow.performClick()
            assertMapCamera(scenario, tilt = 25f, zoom = 3f)

            options.performClick()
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
            compose.onNodeWithTag("recommendation-result").assertDoesNotExist()
            compose.onNodeWithTag("navigation-metrics").assertDoesNotExist()
            assertMapCamera(scenario, tilt = 0f, zoom = 0.5f)
            // Keep the same Intent filter so ActivityScenario tracks real lifecycle events
            // after singleTop Gleo delivery; extras do not participate in filter matching.
            scenario.recreate()
            waitFor("native-navigation-map")
            compose.onNodeWithTag("navigation-metrics").assertDoesNotExist()
            compose.onNodeWithTag("journey-title").assertTextContains("안양으로 출근중")
        }
    }

    private fun assertMapCamera(
        scenario: ActivityScenario<MainActivity>,
        tilt: Float,
        zoom: Float? = null,
    ) {
        val tolerance = .05f
        compose.waitUntil("Kakao map tilt $tilt and zoom $zoom", 10_000) {
            var matches = false
            scenario.onActivity { activity ->
                val map = findMap(activity.window.decorView)
                matches = map != null &&
                    abs(map.tilt - tilt) <= tolerance &&
                    (zoom == null || abs(map.zoom - zoom) <= tolerance)
            }
            matches
        }
    }

    private fun findMap(view: View): KNMapView? = when (view) {
        is KNMapView -> view
        is ViewGroup -> (0 until view.childCount).firstNotNullOfOrNull {
            findMap(view.getChildAt(it))
        }
        else -> null
    }

    private fun waitFor(tag: String) {
        compose.waitUntil(60_000) {
            compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
        }
    }
}
