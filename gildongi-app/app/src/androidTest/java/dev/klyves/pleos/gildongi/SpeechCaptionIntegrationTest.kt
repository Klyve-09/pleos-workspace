package dev.klyves.pleos.gildongi

import android.content.Intent
import android.graphics.Bitmap
import android.view.ViewGroup
import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.klyves.pleos.gildongi.agent.contract.VehicleAdviceKind
import dev.klyves.pleos.gildongi.context.journey.RecentJourney
import dev.klyves.pleos.gildongi.data.journey.FileRecentJourneyStore
import dev.klyves.pleos.gildongi.input.gleo.JourneyGleoAction
import dev.klyves.pleos.gildongi.output.policy.VehiclePresentation
import dev.klyves.pleos.gildongi.output.presentation.body
import dev.klyves.pleos.gildongi.output.presentation.speech
import dev.klyves.pleos.gildongi.output.presentation.title
import dev.klyves.pleos.gildongi.output.recommendation.VehicleAdvicePhase
import dev.klyves.pleos.gildongi.output.status.GildongiServiceState
import dev.klyves.pleos.gildongi.ui.home.HomeScreen
import dev.klyves.pleos.gildongi.ui.home.HomeUiState
import dev.klyves.pleos.gildongi.ui.theme.GildongiTheme
import dev.klyves.pleos.tts.PlaybackPhase
import dev.klyves.pleos.tts.PlaybackState
import kotlin.math.roundToInt
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.BeforeClass
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

// 실제 Pleos TTS와 Home을 연결한다. 기본은 P/0이며 주행 항목은 명시적 D fixture로 따로 실행한다.
@RunWith(AndroidJUnit4::class)
class SpeechCaptionIntegrationTest {
    @get:Rule val compose = createEmptyComposeRule()
    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    private val context get() = instrumentation.targetContext

    // 호스트에서 D 주행/D·0을 유지하고 -e verifyDrivingAdvice true -e motion MOVING/SIGNAL_WAIT로 실행한다.
    // 실제 차량·TTS·화면을 검증하며 Gleo 인식과 물리 스피커 청취는 포함하지 않는다.
    @Test
    fun drivingAdviceSpeaksWithCardsLockedAndDoesNotRepeatAfterRecreation() {
        withDrivingJourney("서울역 근처로 함께 여행 중") { scenario ->
            val text = waitForCaption(scenario)
            assertTrue(text == context.getString(VehicleAdviceKind.GROUP_BREAK.speech))
            assertDrivingControlsLocked()
            capture("vehicle-driving-auto-voice.png")
            waitForPhase(scenario, PlaybackPhase.COMPLETE)
            assertCleared(scenario)
            scenario.recreate()
            compose.waitUntil(10_000) {
                var restored = false
                scenario.onActivity {
                    restored = it.vehicleRecommendationOutput.value.proposal?.kind ==
                        VehicleAdviceKind.GROUP_BREAK
                }
                restored
            }
            assertDrivingControlsLocked()
            assertQuietFor(scenario, 4_000L)
        }
    }

    @Test
    fun drivingDoesNotNarrateNoProposalStatus() {
        withDrivingJourney("서울역 근처로 여행 중") { scenario ->
            compose.waitUntil(15_000) {
                var noProposal = false
                scenario.onActivity {
                    noProposal = it.vehicleRecommendationOutput.value.phase ==
                        VehicleAdvicePhase.NO_PROPOSAL
                }
                noProposal
            }
            assertDrivingControlsLocked()
            assertQuietFor(scenario, 4_000L)
        }
    }

    private fun assertDrivingControlsLocked() {
        compose.onNodeWithTag("restricted-home").assertIsDisplayed()
        for (tag in listOf(
            "home-options",
            "vehicle-guidance-panel",
            "vehicle-agent-read",
            "stop-speech",
            "home-recommendations",
            "recommendation-panel",
        )) {
            compose.onNodeWithTag(tag).assertDoesNotExist()
        }
    }

    private fun assertQuietFor(scenario: ActivityScenario<MainActivity>, millis: Long) {
        val deadline = android.os.SystemClock.elapsedRealtime() + millis
        while (android.os.SystemClock.elapsedRealtime() < deadline) {
            scenario.onActivity {
                assertFalse(it.serviceState.value.playback.isBusy)
                assertNull(it.serviceState.value.speechText)
            }
            android.os.SystemClock.sleep(100)
        }
    }

    private fun withDrivingJourney(text: String, check: (ActivityScenario<MainActivity>) -> Unit) {
        val args = InstrumentationRegistry.getArguments()
        assumeTrue(
            "Requires an explicit driving console fixture",
            args.getString("verifyDrivingAdvice") == "true",
        )
        val motion = VehiclePresentation.valueOf(requireNotNull(args.getString("motion")))
        assertTrue(
            motion == VehiclePresentation.MOVING || motion == VehiclePresentation.SIGNAL_WAIT,
        )
        withJourney(
            text,
            waitForAutomaticSpeech = false,
            expectedPresentation = motion,
            check = check,
        )
    }

    // 새 여정 접수 뒤 버튼 조작 없이 실제 Pleos TTS가 차량 제안의 음성 요약을 재생하는지 확인한다.
    @Test
    fun vehicleAdviceAutomaticallyReadsItsBriefSpeechWithoutATap() = withJourney(
        "서울역 근처로 함께 여행 중",
        waitForAutomaticSpeech = false,
    ) { scenario ->
        var kind: VehicleAdviceKind? = null
        compose.waitUntil(15_000) {
            scenario.onActivity { kind = it.vehicleRecommendationOutput.value.proposal?.kind }
            kind != null
        }
        val advice = requireNotNull(kind)
        val text = waitForCaption(scenario)
        assertTrue(text == context.getString(advice.speech))
        assertTrue(
            text.length < (context.getString(advice.title) + context.getString(advice.body)).length,
        )
        capture("vehicle-auto-voice.png")
        waitForPhase(scenario, PlaybackPhase.COMPLETE)
        assertCleared(scenario)
        scenario.recreate()
        compose.waitUntil(10_000) {
            var restored = false
            scenario.onActivity {
                restored = it.vehicleRecommendationOutput.value.proposal?.kind == advice
            }
            restored
        }
        val deadline = android.os.SystemClock.elapsedRealtime() + 4_000L
        while (android.os.SystemClock.elapsedRealtime() < deadline) {
            scenario.onActivity { assertFalse(it.serviceState.value.playback.isBusy) }
            android.os.SystemClock.sleep(100)
        }
    }

    // 이전 이동 확인 이유·실제 시작 TTS·Gleo 계속 Intent 후 자동 낭독을 확인한다.
    // Gleo 인식 대신 Intent를 전달한다. 마이크 인식·물리 스피커 청취 시험은 아니다.
    @Test
    fun previousJourneyExplainsVoiceContinuationAndAutomaticallyReadsAfterConfirmation() {
        val recentFile = context.filesDir.resolve(FileRecentJourneyStore.FILE_NAME)
        val backup = recentFile.takeIf { it.exists() }?.readBytes()
        val text = "서울역 근처로 함께 여행 중"
        val launcher = Intent(Intent.ACTION_MAIN).setClass(context, MainActivity::class.java)
            .addCategory(Intent.CATEGORY_LAUNCHER).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            runBlocking {
                FileRecentJourneyStore(
                    context,
                ).write(RecentJourney("voice-previous", text, System.currentTimeMillis()))
            }
            ActivityScenario.launch<MainActivity>(launcher).use { scenario ->
                try {
                    compose.waitUntil(15_000) {
                        var waiting = false
                        scenario.onActivity {
                            waiting =
                                it.vehicleRecommendationOutput.value.phase ==
                                VehicleAdvicePhase.CONFIRMING_PREVIOUS
                        }
                        waiting
                    }
                    compose.onNodeWithTag("vehicle-agent-heading")
                        .assertTextEquals(
                            context.getString(R.string.vehicle_agent_confirming_title),
                        )
                    compose.onNodeWithTag("vehicle-guidance-message")
                        .assertTextEquals(context.getString(R.string.vehicle_agent_confirming))
                    compose.onNodeWithTag("vehicle-agent-read").assertDoesNotExist()
                    assertTrue(
                        waitForCaption(scenario) ==
                            context.getString(R.string.entry_previous_prompt, text),
                    )
                    capture("vehicle-confirming-voice.png")
                    waitForPhase(scenario, PlaybackPhase.COMPLETE)

                    context.startActivity(
                        Intent(context.packageName + "." + JourneyGleoAction.CONTINUE_FUNCTION)
                            .setPackage(
                                context.packageName,
                            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    )
                    var kind: VehicleAdviceKind? = null
                    compose.waitUntil(10_000) {
                        scenario.onActivity {
                            kind =
                                it.vehicleRecommendationOutput.value.proposal?.kind
                        }
                        kind != null
                    }
                    assertTrue(
                        waitForCaption(scenario) == context.getString(requireNotNull(kind).speech),
                    )
                    waitForPhase(scenario, PlaybackPhase.COMPLETE)
                } finally {
                    scenario.onActivity { it.intent = launcher }
                }
            }
        } finally {
            if (backup == null) recentFile.delete() else recentFile.writeBytes(backup)
        }
    }

    @Test
    fun actualSpeechCaptionClearsOnCompletionStopAndBackground() = withJourney { scenario ->
        compose.onNodeWithTag("demo-speech-caption").assertDoesNotExist()
        readVehicle()
        val firstText = waitForCaption(scenario)
        assertTrue(firstText.startsWith(context.getString(R.string.vehicle_read_intro)))
        val subtitle = compose.onNode(
            hasText(firstText) and hasAnyAncestor(hasTestTag("demo-speech-caption")),
        ).assertIsDisplayed().assertTextEquals(firstText)
        subtitle.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { getLayout ->
            val layouts = mutableListOf<TextLayoutResult>()
            assertTrue(getLayout(layouts))
            assertFalse(
                "The actual narration must not be clipped",
                layouts.single().hasVisualOverflow,
            )
        }
        val caption = compose.onNodeWithTag("demo-speech-caption").getUnclippedBoundsInRoot()
        val home = compose.onNodeWithTag("home-screen").getUnclippedBoundsInRoot()
        assertTrue(
            "Caption belongs at the bottom of Home",
            caption.top > (home.top + home.bottom) / 2f,
        )
        assertTrue("Caption stays inside Home", caption.bottom <= home.bottom)
        capture("demo-caption-wide.png")
        waitForPhase(scenario, PlaybackPhase.COMPLETE)
        assertCleared(scenario)

        readVehicle()
        waitForCaption(scenario)
        compose.onNodeWithTag("stop-speech").performClick()
        waitForPhase(scenario, PlaybackPhase.STOPPED)
        assertCleared(scenario)

        readVehicle()
        waitForCaption(scenario)
        scenario.moveToState(androidx.lifecycle.Lifecycle.State.CREATED)
        scenario.onActivity { assertNull(it.serviceState.value.speechText) }
        scenario.moveToState(androidx.lifecycle.Lifecycle.State.RESUMED)
        assertCleared(scenario)
    }

    // 화면 검사만을 위한 긴 문장 fixture다. 이 테스트는 TTS 재생/음성 인식의 근거로 쓰지 않는다.
    @Test
    fun compactDarkCaptionKeepsFullTextAtLargeFontScale() = withJourney { scenario ->
        val text = ("서울역 주변에서 잠깐 쉬어 갈 카페를 확인했어요. 장소와 자동차 경로를 확인한 뒤 안내를 시작해 주세요. ")
            .repeat(5).take(260)
        scenario.onActivity { activity ->
            val view = activity.findViewById<ViewGroup>(android.R.id.content).getChildAt(0)
            val density = activity.resources.displayMetrics.density
            view.layoutParams = view.layoutParams.apply {
                width = (628 * density).roundToInt()
                height = (855 * density).roundToInt()
            }
            activity.setContent {
                val density = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(density.density, 1.3f)) {
                    GildongiTheme(darkTheme = true) {
                        HomeScreen(
                            state = HomeUiState(
                                services = GildongiServiceState(
                                    presentation = VehiclePresentation.PARKED,
                                    playback = PlaybackState(PlaybackPhase.PLAYING),
                                    speechText = text,
                                ),
                                preview = true,
                            ),
                            onAboutClick = {},
                            onNextRecommendation = {},
                            onSaveRecommendation = {},
                        )
                    }
                }
            }
        }
        compose.onNode(hasText(text) and hasAnyAncestor(hasTestTag("demo-speech-caption")))
            .assertIsDisplayed().performSemanticsAction(
                SemanticsActions.GetTextLayoutResult,
            ) { getLayout ->
                val layouts = mutableListOf<TextLayoutResult>()
                assertTrue(getLayout(layouts))
                assertFalse("The entire long subtitle must fit", layouts.single().hasVisualOverflow)
            }
        capture("demo-caption-compact-dark.png")
    }

    private fun readVehicle() {
        compose.onNodeWithTag("home-options").performClick()
        compose.onNodeWithTag("read-vehicle").performClick()
    }

    private fun waitForCaption(scenario: ActivityScenario<MainActivity>): String {
        var text: String? = null
        compose.waitUntil(20_000) {
            scenario.onActivity {
                val state = it.serviceState.value
                if (state.playback.phase == PlaybackPhase.PLAYING) text = state.speechText
            }
            !text.isNullOrBlank()
        }
        compose.onNodeWithTag("demo-speech-caption").assertIsDisplayed()
        return requireNotNull(text)
    }

    private fun waitForPhase(scenario: ActivityScenario<MainActivity>, phase: PlaybackPhase) {
        compose.waitUntil(20_000) {
            var matches = false
            scenario.onActivity { matches = it.serviceState.value.playback.phase == phase }
            matches
        }
    }

    private fun assertCleared(scenario: ActivityScenario<MainActivity>) {
        scenario.onActivity { assertNull(it.serviceState.value.speechText) }
        compose.onNodeWithTag("demo-speech-caption").assertDoesNotExist()
    }

    private fun withJourney(
        situationText: String = "서울역 근처로 여행 중",
        waitForAutomaticSpeech: Boolean = true,
        expectedPresentation: VehiclePresentation = VehiclePresentation.PARKED,
        check: (ActivityScenario<MainActivity>) -> Unit,
    ) {
        val recentFile = context.filesDir.resolve(FileRecentJourneyStore.FILE_NAME)
        val backup = recentFile.takeIf { it.exists() }?.readBytes()
        try {
            val intent = Intent(context.packageName + "." + JourneyGleoAction.FUNCTION)
                .setPackage(context.packageName)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                .putExtra("situationText", situationText)
            ActivityScenario.launch<MainActivity>(intent).use { scenario ->
                compose.waitUntil(10_000) {
                    var ready = false
                    scenario.onActivity {
                        ready = it.serviceState.value.presentation == expectedPresentation
                    }
                    ready
                }
                if (waitForAutomaticSpeech) {
                    waitForCaption(scenario)
                    waitForPhase(scenario, PlaybackPhase.COMPLETE)
                }
                check(scenario)
            }
        } finally {
            if (backup == null) recentFile.delete() else recentFile.writeBytes(backup)
        }
    }

    private fun capture(name: String) {
        // Compose semantics can settle before the native window/splash transition is drawn.
        compose.waitForIdle()
        instrumentation.waitForIdleSync()
        android.os.SystemClock.sleep(1_000)
        val image = instrumentation.uiAutomation.takeScreenshot()
        context.cacheDir.resolve(name).outputStream().use {
            image.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
        image.recycle()
    }

    companion object {
        @JvmStatic
        @BeforeClass
        fun allowVehicleTestData() {
            val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
            val name = InstrumentationRegistry.getInstrumentation().targetContext.packageName
            for (permission in listOf(
                "android.car.permission.CAR_SPEED",
                "android.car.permission.CAR_ENERGY",
            )) {
                automation.grantRuntimePermission(name, permission)
            }
        }
    }
}
