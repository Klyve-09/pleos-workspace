package dev.klyves.pleos.gildongi

import android.content.Intent
import android.location.Location
import android.os.Bundle
import android.os.SystemClock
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
import dev.klyves.pleos.gildongi.context.model.TripSnapshot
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

// 범위: 외부 GPX → 에뮬레이터 GPS → Pleos 위치 → Kakao 안내 연결을 확인하는 선택 실행 계측이다.
// gpxReplay=true와 별도 재생 도구가 필요하며 차량 P·0을 유지한다. 실제 주행·전체 경로·도착 검증은 아니다.
@RunWith(AndroidJUnit4::class)
class GpxNavigationIntegrationTest {
    @get:Rule val compose = createEmptyComposeRule()

    // 검증: 일반 GPX 모드는 GPS 이동 후 새 진행값의 거리·시간 갱신과 경로 번호 일치·수동 종료를 확인한다.
    // OSRM 원본과 Kakao 경로는 달라 재탐색 때 남은 수치가 증가할 수 있다. 단조 감소나 경로 정확성은 보장하지 않는다.
    // 범위: tripTraceSeconds 모드는 상태 기록·이벤트 버퍼 유실 검사다. gpxValidation 값으로 두 모드의 결과를 구분한다.
    // 호스트 재생 도구의 단일 계측 결과 계약을 유지한다. 기록 모드 통과는 일반 모드의 이동 검증 통과를 뜻하지 않는다.
    @Test
    fun configuredGpxReplayVerifiesMovementOrRecordsIntegratedTrace() {
        val seconds = InstrumentationRegistry.getArguments().getString("tripTraceSeconds")?.toLong()
        if (seconds != null) assertTrue("Trace duration must be positive", seconds > 0)
        verifyGuidance(seconds)
    }

    private fun verifyGuidance(traceSeconds: Long?) {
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
            // 안내 시작 이벤트와 화면 수치는 첫 유효 경로 진행값보다 먼저 도착할 수 있다.
            // 조건을 만족한 동일 스냅샷을 보관해 비동기 콜백 사이의 다른 상태를 기준값으로 읽지 않는다.
            var initialSnapshot: TripSnapshot? = null
            compose.waitUntil("First valid route progress after guidance starts", 15_000) {
                val state = trip.value
                initialSnapshot = state.snapshot.takeIf {
                    it.location.wgs84 != null &&
                        it.routeProgress != null &&
                        state.recentEvents.any { event ->
                            event.change == TripChange.GuidanceStarted
                        }
                }
                initialSnapshot != null
            }
            val baseline = requireNotNull(initialSnapshot)
            val beforeFix = requireNotNull(baseline.location.wgs84)
            assertTrue("GPS fixture must start at Ilsan Station", nearIlsanStation(beforeFix))
            val before = requireNotNull(baseline.routeProgress)
            assertTrue(
                "A real long-distance route must have been calculated",
                before.remainingMeters > 100_000,
            )
            if (traceSeconds != null) {
                traceTrip(trip, traceSeconds)
                instrumentation.sendStatus(
                    0,
                    Bundle().apply {
                        putString("gpxValidation", "trace_only")
                    },
                )
                return@use
            }
            instrumentation.sendStatus(
                0,
                Bundle().apply {
                    putString("gpxPhase", "guiding")
                    putInt("remainingMetersAtStart", before.remainingMeters)
                    putInt("remainingSecondsAtStart", before.remainingSeconds)
                    putLong("routeRevisionAtStart", before.routeRevision)
                },
            )
            var updatedSnapshot: TripSnapshot? = null
            compose.waitUntil(120_000) {
                val candidate = trip.value.snapshot
                val after = candidate.location.wgs84
                val progress = candidate.routeProgress
                val updated = after != null &&
                    distanceFrom(beforeFix, after) > 100 &&
                    progress != null &&
                    progress.receivedAtElapsedMillis > before.receivedAtElapsedMillis &&
                    progress.remainingMeters > 0 &&
                    progress.remainingSeconds > 0 &&
                    abs(progress.remainingMeters - before.remainingMeters) >= 90 &&
                    progress.remainingSeconds != before.remainingSeconds
                if (updated) updatedSnapshot = candidate
                updated
            }
            // 갱신을 확인한 동일 상태로 위치·경로·수치를 대조한다. 다음 재탐색 콜백의 중간 상태와 섞지 않는다.
            val snapshot = requireNotNull(updatedSnapshot)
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
                    putString("gpxValidation", "movement_and_progress_update")
                    putString("gpxPhase", "movement_verified")
                    putInt(
                        "remainingSecondsAfter",
                        requireNotNull(snapshot.routeProgress).remainingSeconds,
                    )
                    putLong(
                        "routeRevisionAfter",
                        requireNotNull(snapshot.routeProgress).routeRevision,
                    )
                    putString(
                        "gpsDisplacementMeters",
                        distanceFrom(beforeFix, afterFix).toString(),
                    )
                    putString(
                        "remainingKilometersBefore",
                        (before.remainingMeters / 1_000.0).toString(),
                    )
                    putString(
                        "remainingKilometersAfter",
                        (
                            requireNotNull(snapshot.routeProgress).remainingMeters /
                                1_000.0
                            ).toString(),
                    )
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
