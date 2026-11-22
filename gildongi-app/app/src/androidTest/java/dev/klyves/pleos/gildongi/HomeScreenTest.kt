package dev.klyves.pleos.gildongi

import android.content.Intent
import android.os.SystemClock
import android.view.KeyEvent
import android.view.ViewGroup
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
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
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.klyves.pleos.designsystem.theme.AstaSans
import dev.klyves.pleos.gildongi.data.journey.FileRecentJourneyStore
import dev.klyves.pleos.gildongi.input.gleo.JourneyGleoAction
import dev.klyves.pleos.gildongi.output.policy.VehiclePresentation
import dev.klyves.pleos.gildongi.output.policy.vehiclePresentation
import kotlin.math.abs
import kotlin.math.roundToInt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

// 범위: 실제 MainActivity와 SDK 공급자를 사용하되 Gleo 발화 대신 Intent를 직접 전달하는 UI 계측이다.
// 범위: 차량 P·차속 0·플랫폼 UX 제한 없음이 외부에서 준비되어야 한다. 아래 권한 부여는 차량값을 설정하지 않는다.
// 검토: 넓은 창과 제한한 한 크기의 배치만 확인한다. 실제 창 크기 변경·글자 배율·주야간·주행 전환 조합은 별도 검증이 필요하다.
@RunWith(AndroidJUnit4::class)
class HomeScreenTest {
    @get:Rule val compose = createEmptyComposeRule()
    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    private val context get() = instrumentation.targetContext
    private val journeyText = "군산으로 여행 중"
    private val titleInHeader = hasTestTag("journey-title") and
        hasAnyAncestor(hasTestTag("home-header"))

    // 검증: 정차한 실제 Home의 제목·상태·지도/추천 배치를 확인한다.
    @Test
    fun parkedHomeEmphasizesRecommendationsWithTallerMap() = withActiveJourney {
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
        val recommendations = compose.onNodeWithTag("home-recommendations")
            .assertIsDisplayed().getUnclippedBoundsInRoot()
        assertTrue(
            "Recommendation panel must sit to the right of the map panel",
            recommendations.left > journey.right,
        )
        assertTrue(
            "Map and recommendation widths must have a 4:6 ratio",
            abs(
                (journey.right - journey.left) / (recommendations.right - recommendations.left) -
                    4f / 6f,
            ) < .02f,
        )
        assertTrue(
            "The map panel must use 80% of the recommendation column height",
            abs(
                (journey.bottom - journey.top) / (recommendations.bottom - recommendations.top) -
                    .8f,
            ) <
                .02f,
        )
        val vehicle = compose.onNodeWithTag("vehicle-guidance-panel")
            .assertIsDisplayed().getUnclippedBoundsInRoot()
        val places = compose.onNodeWithTag("recommendation-panel")
            .assertIsDisplayed().getUnclippedBoundsInRoot()
        assertTrue(
            "Vehicle guidance must sit above Agent recommendations",
            vehicle.bottom < places.top,
        )
        assertTrue(
            "Vehicle and Agent heights must have a 3:7 ratio",
            abs((vehicle.bottom - vehicle.top) / (places.bottom - places.top) - 3f / 7f) < .02f,
        )
        assertEquals(recommendations.top.value, vehicle.top.value, 1f)
        assertEquals(recommendations.bottom.value, places.bottom.value, 1f)
        compose.onNodeWithTag("read-vehicle").assertDoesNotExist()
    }

    // 검증: 긴 이동 상황도 한 줄 제목으로 표시하고 의미 텍스트·통합 여정 상태·더보기에는 원문을 유지한다.
    @Test
    fun longJourneyTitleUsesOneLineAndMorePreservesTheFullSituation() {
        val text = "서울역 근처로 출근 중. 중간에 커피를 마시고 도착하면 주차할 곳을 확인하고 싶어요."
        withActiveJourney(text) { scenario ->
            val title = compose.onNode(titleInHeader).assertIsDisplayed().assertTextEquals(text)
            title.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { getLayout ->
                val layouts = mutableListOf<TextLayoutResult>()
                assertTrue(getLayout(layouts))
                val layout = layouts.single()
                assertEquals("The long journey title must stay on one line", 1, layout.lineCount)
                assertTrue("The long title must use an ellipsis", layout.isLineEllipsized(0))
            }
            scenario.onActivity {
                assertEquals(text, it.tripState.value.snapshot.journey.context?.situationText)
            }
            compose.onNodeWithTag("home-options").performClick()
            compose.onNodeWithTag("journey-situation-details")
                .assertIsDisplayed().assertTextEquals(text)
            compose.onNodeWithText(context.getString(R.string.close_notice)).performClick()
            waitForParkedHome(scenario, text)
        }
    }

    // 검증: Compose 뷰를 628×855dp로 제한해 차량 제안→장소 추천→지도 순서를 확인한다.
    @Test
    fun compactActiveJourneyPlacesRecommendationsBeforeMap() = withActiveJourney { scenario ->
        scenario.onActivity { activity ->
            // 범위: 실제 공급자와 상태는 유지하고 뷰 크기만 제한한다. 시스템 창/Configuration 변경을 재현하지는 않는다.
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
        val vehicle = compose.onNodeWithTag("vehicle-guidance-panel")
            .assertIsDisplayed().getUnclippedBoundsInRoot()
        val journey = compose.onNodeWithTag("journey-context-panel")
            .getUnclippedBoundsInRoot()
        val recommendations = compose.onNodeWithTag(
            "recommendation-panel",
        ).getUnclippedBoundsInRoot()
        assertTrue(
            "Compact home must keep vehicle guidance and Agent recommendations before the map",
            vehicle.bottom < recommendations.top && recommendations.bottom < journey.top,
        )
    }

    // 검증: 앱 소개에서 시스템 뒤로 가기를 누르면 기존 이동 상황 제목의 Home으로 돌아오는지 확인한다.
    @Test
    fun systemBackFromAboutReturnsToTheActiveJourney() = withActiveJourney { scenario ->
        openAbout()
        instrumentation.sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
        waitForParkedHome(scenario)
    }

    // 검증: 앱 소개를 연 채 Activity를 재생성하면 팝업이 유지되고 닫은 뒤 기존 이동 상황이 표시되는지 확인한다.
    @Test
    fun aboutAndActiveJourneySurviveActivityRecreation() = withActiveJourney { scenario ->
        openAbout()
        scenario.recreate()

        waitForAbout()
        compose.onNodeWithText(context.getString(R.string.close_notice))
            .assertIsDisplayed().performClick()
        waitForParkedHome(scenario)
    }

    private fun withActiveJourney(
        text: String = journeyText,
        check: (ActivityScenario<MainActivity>) -> Unit,
    ) {
        val recentFile = context.filesDir.resolve(FileRecentJourneyStore.FILE_NAME)
        val backup = recentFile.takeIf { it.exists() }?.readBytes()
        try {
            val intent = Intent(context.packageName + "." + JourneyGleoAction.FUNCTION)
                .setPackage(context.packageName)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                .putExtra("situationText", text)
            ActivityScenario.launch<MainActivity>(intent).use { scenario ->
                waitForParkedHome(scenario, text)
                check(scenario)
            }
        } finally {
            if (backup == null) recentFile.delete() else recentFile.writeBytes(backup)
        }
    }

    // 실제 수집 신호로 정차 조건을 확인한 뒤 제목·메뉴·팝업의 표시 상태를 검사한다.
    private fun waitForParkedHome(
        scenario: ActivityScenario<MainActivity>,
        text: String = journeyText,
    ) {
        compose.waitUntil(timeoutMillis = 10_000) {
            var parked = false
            scenario.onActivity {
                parked = vehiclePresentation(
                    it.tripState.value.snapshot.vehicle,
                    SystemClock.elapsedRealtime(),
                ) == VehiclePresentation.PARKED
            }
            parked &&
                compose.onAllNodesWithTag("home-options").fetchSemanticsNodes().isNotEmpty() &&
                compose.onAllNodes(titleInHeader).fetchSemanticsNodes().isNotEmpty() &&
                compose.onAllNodes(isDialog()).fetchSemanticsNodes().isEmpty()
        }
        compose.onNode(titleInHeader).assertIsDisplayed().assertTextEquals(text)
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
