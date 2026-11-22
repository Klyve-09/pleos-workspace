package dev.klyves.pleos.gildongi

import android.content.Intent
import android.location.Location
import android.os.Bundle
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

    // GPX로 이동한 뒤 같은 여정의 안내 거리·시간 갱신과 수동 종료를 확인한다.
    @Test
    fun configuredGpxReplayUpdatesGuidanceProgress() {
        assumeTrue(
            "Pass gpxReplay=true with external GPS playback and vehicle Park/0 inputs.",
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
