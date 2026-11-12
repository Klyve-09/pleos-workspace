package dev.klyves.pleos.gildongi

import android.content.Intent
import android.location.Location
import android.os.Bundle
import android.os.SystemClock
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
import dev.klyves.pleos.gildongi.context.engine.TripContextEngine
import dev.klyves.pleos.gildongi.context.event.TripChange
import dev.klyves.pleos.gildongi.context.model.GuidanceEnd
import dev.klyves.pleos.gildongi.context.model.TripFix
import dev.klyves.pleos.gildongi.context.model.TripMotion
import dev.klyves.pleos.gildongi.context.model.TripSignal
import dev.klyves.pleos.vehicle.SignalStatus
import kotlin.math.abs
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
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
        ActivityScenario.launch<MainActivity>(
            Intent(context.packageName + ".OPEN_JOURNEY_CONTEXT")
                .setPackage(context.packageName)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                .putExtra("situationText", "군산으로 여행 중"),
        ).use { scenario ->
            lateinit var trip: StateFlow<TripContextEngine.State>
            scenario.onActivity { trip = it.tripState }
            waitFor("native-navigation-map")
            compose.waitUntil(15_000) {
                val snapshot = trip.value.snapshot
                snapshot.quality[TripSignal.LOCATION] == SignalStatus.AVAILABLE &&
                    snapshot.location.wgs84?.let(::nearIlsanStation) == true
            }
            val choose = compose.onNodeWithTag("choose-destination")
            if (!choose.isDisplayed()) choose.performScrollTo()
            choose.assertIsEnabled().performClick()
            compose.onNodeWithTag("destination-gunsan").performClick()
            compose.onNodeWithTag("confirm-destination").assertIsEnabled().performClick()
            waitFor("navigation-metrics")
            compose.onNodeWithTag("navigation-destination").assertTextContains("군산시청")
            compose.waitUntil(15_000) {
                trip.value.snapshot.location.wgs84 != null &&
                    trip.value.recentEvents.any { it.change == TripChange.GuidanceStarted }
            }
            val beforeFix = requireNotNull(trip.value.snapshot.location.wgs84)
            assertTrue("GPS fixture must start at Ilsan Station", nearIlsanStation(beforeFix))
            val before = remainingKilometers()
            assertTrue("A real long-distance route must have been calculated", before > 100)
            val traceSeconds = InstrumentationRegistry.getArguments().getString("tripTraceSeconds")
                ?.toLong()
            if (traceSeconds != null) {
                traceTrip(trip, traceSeconds)
                return@use
            }
            instrumentation.sendStatus(0, Bundle().apply { putString("gpxPhase", "guiding") })
            compose.waitUntil(120_000) {
                val after = trip.value.snapshot.location.wgs84
                after != null &&
                    distanceFrom(beforeFix, after) > 100 &&
                    trip.value.snapshot.routeProgress != null &&
                    abs(remainingKilometers() - before) >= 0.09
            }
            val snapshot = trip.value.snapshot
            val afterFix = requireNotNull(snapshot.location.wgs84)
            assertEquals(TripMotion.PARKED, snapshot.motion)
            assertEquals(
                snapshot.navigation.routeRevision,
                snapshot.routeProgress?.routeRevision,
            )
            assertTrue(trip.value.recentEvents.any { it.change == TripChange.RouteChanged })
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
            val options = compose.onNodeWithTag("navigation-options")
            if (!options.isDisplayed()) options.performScrollTo()
            options.performClick()
            val stop = compose.onNodeWithTag("stop-navigation")
            if (!stop.isDisplayed()) stop.performScrollTo()
            stop.assertIsEnabled().performClick()
            compose.waitUntil(10_000) {
                trip.value.recentEvents.any {
                    it.change ==
                        TripChange.GuidanceEnded(GuidanceEnd.USER_REQUEST)
                }
            }
            assertEquals(snapshot.journey.id, trip.value.snapshot.journey.id)
        }
    }

    private fun traceTrip(trip: StateFlow<TripContextEngine.State>, seconds: Long) {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val start = SystemClock.elapsedRealtime()
        var cursor = trip.value.discardedThrough
        instrumentation.sendStatus(0, Bundle().apply { putString("gpxPhase", "guiding") })
        while (SystemClock.elapsedRealtime() - start < seconds * 1_000) {
            val now = SystemClock.elapsedRealtime()
            val state = trip.value
            val snapshot = state.snapshot
            val fix = snapshot.location.wgs84
            val progress = snapshot.navigation.progress
            val vehicle = snapshot.vehicle
            val events = state.recentEvents.filter { it.sequence > cursor }
            assertTrue("Trip trace fell behind the event buffer", cursor >= state.discardedThrough)
            cursor = events.lastOrNull()?.sequence ?: cursor
            val row = JSONObject().apply {
                put("tMs", now - start)
                put("session", snapshot.session)
                put("stateRevision", snapshot.revision)
                put("route", snapshot.navigation.routeRevision)
                put("motion", snapshot.motion.name)
                put("gear", vehicle.gear.value?.name)
                put("speed", vehicle.speedMetersPerSecond.value?.toDouble())
                put("speedAt", vehicle.speedMetersPerSecond.updatedAtMillis)
                put("range", vehicle.rangeMeters.value?.toDouble())
                put("rangeAt", vehicle.rangeMeters.updatedAtMillis)
                put("battery", vehicle.batteryPercent.value)
                put("lat", fix?.latitude)
                put("lon", fix?.longitude)
                put("fixUtc", fix?.sourceUtcMillis)
                put("fixAt", fix?.receivedAtElapsedMillis)
                put("confidence", fix?.confidence?.takeIf { it.isFinite() }?.toDouble())
                put("remainingM", progress?.remainingMeters)
                put("remainingS", progress?.remainingSeconds)
                put("progressAt", progress?.receivedAtElapsedMillis)
                put("etaUtc", progress?.estimatedArrivalUtcMillis)
                put("margin", snapshot.rangeMarginMeters)
                put("gpsComparison", snapshot.vehicleGps.status.name)
                put("gpsMismatch", snapshot.vehicleGps.confirmedMismatch?.name)
                put("gpsMps", snapshot.vehicleGps.gpsMetersPerSecond)
                put("etaStatus", snapshot.etaChangeStatus.name)
                put("energyStatus", snapshot.energyReserveStatus.name)
                put(
                    "quality",
                    JSONObject(
                        snapshot.quality.mapKeys {
                            it.key.name
                        }.mapValues { it.value.name },
                    ),
                )
                put(
                    "events",
                    JSONArray(
                        events.map {
                            JSONObject()
                                .put("sequence", it.sequence)
                                .put("session", it.session)
                                .put("stateRevision", it.stateRevision)
                                .put("entryRevision", it.entryRevision)
                                .put("route", it.routeRevision)
                                .put("elapsedMs", it.elapsedMillis)
                                .put("change", it.change.toString())
                        },
                    ),
                )
            }
            instrumentation.sendStatus(0, Bundle().apply { putString("tripTrace", row.toString()) })
            Thread.sleep(250)
        }
        instrumentation.sendStatus(0, Bundle().apply { putString("gpxPhase", "trip_recorded") })
    }

    private fun remainingKilometers(): Double {
        val nodes = compose.onAllNodesWithTag("navigation-metrics").fetchSemanticsNodes()
        if (nodes.isEmpty()) return Double.NaN
        val text = nodes.single().config[SemanticsProperties.Text].joinToString { it.text }
        return Regex("[0-9]+[.,][0-9]+").find(text)?.value
            ?.replace(',', '.')?.toDouble() ?: Double.NaN
    }

    private fun distanceFrom(a: TripFix, b: TripFix): Float = FloatArray(1).also {
        Location.distanceBetween(a.latitude, a.longitude, b.latitude, b.longitude, it)
    }[0]

    private fun nearIlsanStation(fix: TripFix): Boolean =
        distanceFrom(fix, fix.copy(latitude = 37.682464, longitude = 126.769984)) < 100

    private fun waitFor(tag: String) {
        compose.waitUntil(60_000) {
            compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
        }
    }
}
