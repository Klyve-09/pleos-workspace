package dev.klyves.pleos.gildongi

import android.content.Intent
import android.location.Location
import android.os.Bundle
import androidx.compose.ui.semantics.SemanticsProperties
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
import dev.klyves.pleos.location.LocationFix
import dev.klyves.pleos.location.LocationState
import dev.klyves.pleos.location.PleosLocationClient
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.abs
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Real emulator GPS -> Pleos FusedLocation -> embedded Kakao guidance; no mock SDK data. */
@RunWith(AndroidJUnit4::class)
class GpxNavigationIntegrationTest {
    @get:Rule val compose = createEmptyComposeRule()

    @Test
    fun gpxMovementUpdatesEmbeddedGuidance() {
        assumeTrue(
            "Use scripts/replay-gildongi-route.py --verify-navigation to provide GPS and Park inputs.",
            InstrumentationRegistry.getArguments().getString("gpxReplay") == "true",
        )
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val latestFix = AtomicReference<LocationFix>()
        lateinit var location: PleosLocationClient
        instrumentation.runOnMainSync {
            location = PleosLocationClient(
                context,
                object : PleosLocationClient.Listener {
                    override fun onState(state: LocationState) {
                        if (state.phase == LocationState.Phase.AVAILABLE) latestFix.set(state.fix)
                    }
                },
            )
            location.startUpdates()
        }
        try {
            ActivityScenario.launch<MainActivity>(
                Intent(context.packageName + ".OPEN_JOURNEY_CONTEXT")
                    .setPackage(context.packageName)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    .putExtra("situationText", "군산으로 여행 중"),
            ).use {
                waitFor("native-navigation-map")
                val choose = compose.onNodeWithTag("choose-destination")
                if (!choose.isDisplayed()) choose.performScrollTo()
                choose.assertIsEnabled().performClick()
                compose.onNodeWithTag("destination-gunsan").performClick()
                compose.onNodeWithTag("confirm-destination").assertIsEnabled().performClick()
                waitFor("navigation-metrics")
                compose.onNodeWithTag("navigation-destination").assertTextContains("군산시청")
                compose.waitUntil(15_000) { latestFix.get() != null }
                val beforeFix = latestFix.get()
                assertTrue(
                    "GPS fixture must start at Ilsan Station",
                    distanceFrom(
                        beforeFix,
                        LocationFix(37.682464, 126.769984, 0.0, 0f, 0f, beforeFix.timestampMillis),
                    ) < 100,
                )
                val before = remainingKilometers()
                assertTrue("A real long-distance route must have been calculated", before > 100)
                instrumentation.sendStatus(0, Bundle().apply { putString("gpxPhase", "guiding") })
                compose.waitUntil(120_000) {
                    val after = latestFix.get()
                    after != null &&
                        distanceFrom(beforeFix, after) > 100 &&
                        abs(remainingKilometers() - before) >= 0.09
                }
                val afterFix = latestFix.get()
                instrumentation.sendStatus(
                    0,
                    Bundle().apply {
                        putString("gpxPhase", "movement_verified")
                        putString(
                            "gpsDisplacementMeters",
                            distanceFrom(beforeFix, afterFix).toString(),
                        )
                        putString("remainingKilometersBefore", before.toString())
                        putString("remainingKilometersAfter", remainingKilometers().toString())
                    },
                )
                val bitmap = requireNotNull(instrumentation.uiAutomation.takeScreenshot())
                try {
                    context.filesDir.resolve("gpx-navigation.png").outputStream().use { output ->
                        bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, output)
                    }
                } finally {
                    bitmap.recycle()
                }
            }
        } finally {
            instrumentation.runOnMainSync { location.close() }
        }
    }

    private fun remainingKilometers(): Double {
        val nodes = compose.onAllNodesWithTag("navigation-metrics").fetchSemanticsNodes()
        if (nodes.isEmpty()) return Double.NaN
        val text = nodes.single().config[SemanticsProperties.Text].joinToString { it.text }
        return Regex("[0-9]+[.,][0-9]+").find(text)?.value
            ?.replace(',', '.')?.toDouble() ?: Double.NaN
    }

    private fun distanceFrom(a: LocationFix, b: LocationFix): Float = FloatArray(1).also {
        Location.distanceBetween(a.latitude, a.longitude, b.latitude, b.longitude, it)
    }[0]

    private fun waitFor(tag: String) {
        compose.waitUntil(60_000) {
            compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
        }
    }
}
