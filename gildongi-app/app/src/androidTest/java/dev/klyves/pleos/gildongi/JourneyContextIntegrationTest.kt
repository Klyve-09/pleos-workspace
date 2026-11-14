package dev.klyves.pleos.gildongi

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.klyves.pleos.gildongi.app.entry.JourneyContextViewModel
import dev.klyves.pleos.gildongi.context.journey.RecentJourney
import dev.klyves.pleos.gildongi.data.journey.FileRecentJourneyStore
import dev.klyves.pleos.gildongi.input.command.NavigationStart
import dev.klyves.pleos.gildongi.input.gleo.JourneyGleoAction
import dev.klyves.pleos.gildongi.output.presentation.label
import dev.klyves.pleos.gleo.GleoTransport
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.BeforeClass
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

// 범위: 실제 Activity·ViewModel·파일 저장소를 연결한 계측이며, 음성 대신 구성한 Intent를 직접 전달한다.
// 범위: 테스트 수신기의 Callback 수신을 확인한다. 실제 Gleo 인식·최종 수락·물리 TTS 청취는 검증하지 않는다.
// 범위: 차량 권한만 부여하므로 화면 조작에 필요한 P·차속 0·UX 제한 없음은 실행 환경에서 준비해야 한다.
@RunWith(AndroidJUnit4::class)
class JourneyContextIntegrationTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private var launchedIntent: Intent? = null
    private var scenario: ActivityScenario<MainActivity>? = null
    private val recentFile get() = java.io.File(context.filesDir, FileRecentJourneyStore.FILE_NAME)
    private var backup: ByteArray? = null
    private data class ActionDispatch(val function: String, val sentAtNanos: Long)
    private data class ReceivedCallback(
        val body: JSONObject,
        val receivedAtNanos: Long,
        val dispatch: ActionDispatch?,
    )

    @Volatile private var pendingDispatch: ActionDispatch? = null
    private val callbacks = LinkedBlockingQueue<ReceivedCallback>()
    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.getStringExtra("packageName") == context.packageName) {
                val receivedAt = System.nanoTime()
                callbacks.offer(
                    ReceivedCallback(
                        JSONObject(requireNotNull(intent.getStringExtra("response"))),
                        receivedAt,
                        pendingDispatch,
                    ),
                )
            }
        }
    }

    @Before
    fun captureCallbacks() {
        pendingDispatch = null
        callbacks.clear()
        backup = recentFile.takeIf { it.exists() }?.readBytes()
        recentFile.delete()
        val filter = IntentFilter(GleoTransport.RESPONSE_ACTION)
        if (Build.VERSION.SDK_INT >= 33) {
            context.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            context.registerReceiver(receiver, filter)
        }
    }

    @After
    fun cleanup() {
        try {
            closeScenario()
            assertNull("Every dispatched Gleo action must have a checked Callback", pendingDispatch)
            assertTrue("No unchecked or unexpected Callback may remain", callbacks.isEmpty())
        } finally {
            context.unregisterReceiver(receiver)
            if (backup ==
                null
            ) {
                recentFile.delete()
            } else {
                recentFile.writeBytes(requireNotNull(backup))
            }
        }
    }

    // 검증: debug Gleo 스키마 일부와 최초 Intent의 성공 Callback을 대조하고 이동 상황 문장이 제목·활성 맥락·저장 기록에 반영되는지 확인한다.
    @Test
    fun schemaAndColdActivityApplyTheSameTextToTitleAndRecommendationContext() {
        val schema =
            JSONObject(context.assets.open("schema.json").bufferedReader().use { it.readText() })
        assertEquals(context.packageName, schema.getString("packageName"))
        assertEquals("길동이", schema.getString("invokeWord"))
        val actions = schema.getJSONArray("actionCalls")
        assertEquals(3, actions.length())
        val function = actions.getJSONObject(0).getJSONObject("function")
        assertEquals(JourneyGleoAction.FUNCTION, function.getString("name"))
        assertEquals("activity", function.getString("component"))
        val recommend = actions.getJSONObject(2).getJSONObject("function")
        assertEquals(JourneyGleoAction.RECOMMEND_FUNCTION, recommend.getString("name"))
        assertEquals("activity", recommend.getString("component"))
        assertEquals(0, recommend.getJSONObject("parameters").getJSONArray("required").length())
        scenario = launch(intent("강릉으로 가는중"))
        val result = callback("success")
        assertEquals("강릉으로 가는중", data(result).getString("situationText"))
        assertEquals("context_received", data(result).getString("recommendationState"))
        assertContext("강릉으로 가는중")
        compose.onAllNodesWithText("강릉으로 가는중").assertCountEquals(1)
        compose.onNodeWithText(context.getString(R.string.app_name)).assertDoesNotExist()
        compose.onNode(
            hasText(context.getString(R.string.recommendation_voice_hint)) and
                hasAnyAncestor(hasTestTag("journey-context-panel")),
        ).assertExists()
        compose.onNodeWithTag("recommendation-result").assertDoesNotExist()
    }

    // 검증: 실행 중 짧은 Action·이중 JSON·개별 extra를 접수해 맥락을 갱신하고 공백 정리 및 앱 소개 닫기를 확인한다.
    @Test
    fun runningActivityAcceptsBareDoubleEncodedAndIndividualExtrasWithoutStaleContext() {
        scenario = launch(intent("강릉으로 가는중"))
        callback("success")
        assertContext("강릉으로 가는중")

        sendIntent(
            Intent(JourneyGleoAction.FUNCTION).setPackage(context.packageName)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                .putExtra(
                    GleoTransport.ACTION_PARAM,
                    JSONObject.quote("""{"situationText":"출근중"}"""),
                ),
        )
        val updated = callback("success")
        assertEquals(2L, data(updated).getLong("contextRevision"))
        assertContext("출근중")

        compose.onNodeWithTag("home-options").performClick()
        compose.onNodeWithTag("about-button").performClick()
        sendIntent(
            Intent(context.packageName + "." + JourneyGleoAction.FUNCTION)
                .setPackage(context.packageName).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                .putExtra("situationText", "  안양으로   출근중  "),
        )
        callback("success")
        assertContext("안양으로 출근중")
        compose.onNodeWithTag("about-dialog").assertDoesNotExist()
    }

    // 검증: 누락·공백은 asking, 타입·JSON·길이 오류는 fail이며 기존 맥락을 유지하고 다음 유효 접수만 revision을 올리는지 확인한다.
    @Test
    fun invalidInputsAskOrFailAndLeaveThePreviousContextUntouched() {
        scenario = launch(intent("안양으로 출근중"))
        val originalRevision = data(callback("success")).getLong("contextRevision")
        for ((payload, status) in listOf(
            "{}" to "asking",
            """{"situationText":"   "}""" to "asking",
            """{"situationText":17}""" to "fail",
            "{" to "fail",
            JSONObject().put("situationText", "가".repeat(201)).toString() to "fail",
        )) {
            sendIntent(
                intent("ignored").putExtra(GleoTransport.ACTION_PARAM, payload),
            )
            assertEquals(0, JSONArray(callback(status).getString("data")).length())
            assertContext("안양으로 출근중")
        }
        sendIntent(intent("출근중"))
        assertEquals(originalRevision + 1, data(callback("success")).getLong("contextRevision"))
    }

    // 검증: 안내 요청 목적지는 상황 접수와 함께 처리되고, 잘못된 목적지는 기존 맥락을 유지한 채 fail인지 확인한다.
    // 범위: 실제 안내 시작 여부는 실행 환경의 P·0·위치·지도·네트워크에 따르므로 Callback의 허용된 상태값만 확인한다.
    @Test
    fun destinationRequestReportsGuidanceStateWithTheAppliedContext() {
        scenario = launch(intent("안양으로 출근중"))
        val originalRevision = data(callback("success")).getLong("contextRevision")
        for (payload in listOf(
            """{"situationText":"서울역까지 출근중","destinationName":17}""",
            JSONObject().put("situationText", "서울역까지 출근중")
                .put("destinationName", "가".repeat(101)).toString(),
        )) {
            sendIntent(intent("ignored").putExtra(GleoTransport.ACTION_PARAM, payload))
            assertEquals(0, JSONArray(callback("fail").getString("data")).length())
            assertContext("안양으로 출근중")
        }
        sendIntent(
            intent("ignored").putExtra(
                GleoTransport.ACTION_PARAM,
                """{"situationText":"서울역까지 출근중","destinationName":"  서울역 "}""",
            ),
        )
        val result = data(callback("success"))
        assertEquals(originalRevision + 1, result.getLong("contextRevision"))
        assertEquals("서울역까지 출근중", result.getString("situationText"))
        assertEquals("서울역", result.getString(JourneyGleoAction.DESTINATION_NAME))
        assertTrue(
            result.getString("navigationState") in
                NavigationStart.entries.map(NavigationStart::callbackState),
        )
        assertContext("서울역까지 출근중")
    }

    // 검증: 잘못된 타입·201자 extra는 Activity 재생성 뒤에도 활성 맥락이 되지 않고, 이후 유효 접수의 revision이 1인지 확인한다.
    @Test
    fun coldIndividualExtrasAreValidatedBeforeTheyCanBecomeRestoredState() {
        scenario = launch(
            Intent(context.packageName + "." + JourneyGleoAction.FUNCTION)
                .setPackage(context.packageName).putExtra("situationText", 17),
        )
        callback("fail")
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodesWithTag("journey-title").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("recommendation-search-CONTEXTUAL").assertDoesNotExist()
        assertInvalidEntrySurvivesRecreation()
        closeScenario()
        scenario = launch(
            Intent(JourneyGleoAction.FUNCTION).setPackage(context.packageName)
                .putExtra("situationText", "가".repeat(201)),
        )
        callback("fail")
        compose.waitForIdle()
        compose.onNodeWithTag("recommendation-search-CONTEXTUAL").assertDoesNotExist()
        assertInvalidEntrySurvivesRecreation()
        closeScenario()
        scenario = launch(
            Intent(JourneyGleoAction.FUNCTION).setPackage(context.packageName)
                .putExtra("situationText", "출근중"),
        )
        assertEquals(1L, data(callback("success")).getLong("contextRevision"))
        assertContext("출근중")
    }

    // 검증: Activity 재생성과 기존 작업의 아이콘 복귀에서 Callback 중복을 관찰하지 않고, 같은 문장의 새 Intent는 revision을 올리는지 확인한다.
    @Test
    fun recreationAndLauncherDoNotReplayCallbacksButARepeatedVoiceRequestIsAccepted() {
        scenario = launch(intent("출근중"))
        val revision = data(callback("success")).getLong("contextRevision")
        assertContext("출근중")
        // 범위: 같은 프로세스의 Activity 재생성이다. 프로세스 종료 후 SavedState 복구 시험은 아니다.
        scenario!!.recreate()
        assertContext("출근중")
        assertNull(
            // 범위: 중복 없음은 아래 300ms 관측 구간에 한정된다. 지연된 모든 Callback 부재를 보장하지 않는다.
            "Recreation must not replay the external action",
            callbacks.poll(300, TimeUnit.MILLISECONDS),
        )

        sendIntent(
            Intent(Intent.ACTION_MAIN).setClass(context, MainActivity::class.java)
                .addCategory(Intent.CATEGORY_LAUNCHER).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
        assertContext("출근중")
        assertNull(callbacks.poll(300, TimeUnit.MILLISECONDS))
        sendIntent(intent("출근중"))
        assertEquals(revision + 1, data(callback("success")).getLong("contextRevision"))
    }

    // 검증: 최근 이동 없는 아이콘 실행이 접수 대기 화면을 보이며 재생성 후 시작 안내를 다시 획득하지 않는지 확인한다.
    @Test
    fun iconWithoutARecordWaitsWithOnePromptAndNoInventedRecommendation() {
        scenario = launch(launcherIntent())
        waitForPhase(R.string.entry_waiting)
        compose.onNodeWithTag("app-title").assertIsDisplayed()
            .assertTextEquals(context.getString(R.string.app_name))
        compose.onNodeWithTag("entry-voice-help").assertExists()
        compose.onNodeWithTag("recommendation-card").assertDoesNotExist()
        compose.onNodeWithTag("recommendation-result").assertDoesNotExist()
        compose.onNodeWithTag("recommendation-search-CONTEXTUAL").assertDoesNotExist()
        assertNull(callbacks.poll(300, TimeUnit.MILLISECONDS))
        scenario!!.recreate()
        waitForPhase(R.string.entry_waiting)
        // 범위: 안내를 처리한 상태와 재획득 차단만 검사한다. 실제 TTS 시작·완료 횟수를 관측하지 않는다.
        scenario!!.onActivity { activity ->
            val model = ViewModelProvider(activity)[JourneyContextViewModel::class.java]
            assertTrue(model.state.value.promptHandled)
            assertNull(model.claimStartupPrompt())
        }
        assertNull(callbacks.poll(300, TimeUnit.MILLISECONDS))
    }

    // 검증: 최근 이동을 확인 후보로만 보여 주고 계속하기로 활성화하며, 반복 계속하기의 revision·여정 ID와 앱 복귀 맥락을 확인한다.
    @Test
    fun previousRecordIsOnlyActivatedByContinueAndActiveContinueKeepsItsRevision() {
        val previous = seedRecord()
        scenario = launch(launcherIntent())
        waitForPhase(R.string.entry_confirming)
        compose.onNode(
            hasTestTag("entry-voice-help") and hasAnyAncestor(hasTestTag("map-info-overlay")),
        ).assertIsDisplayed()
        compose.onNodeWithTag("recommendation-search-CONTEXTUAL").assertDoesNotExist()
        sendIntent(continueIntent())
        val result = callback("success", JourneyGleoAction.CONTINUE_FUNCTION)
        assertContext(previous.situationText)
        val revision = data(result).getLong("contextRevision")
        sendIntent(continueIntent())
        assertEquals(
            revision,
            data(
                callback("success", JourneyGleoAction.CONTINUE_FUNCTION),
            ).getLong("contextRevision"),
        )
        assertEquals(previous.id, readRecord()?.id)
        InstrumentationRegistry.getInstrumentation().uiAutomation
            .executeShellCommand("input keyevent 3").close()
        Thread.sleep(500)
        sendIntent(
            Intent(Intent.ACTION_MAIN).setClass(context, MainActivity::class.java)
                .addCategory(Intent.CATEGORY_LAUNCHER).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
        assertContext(previous.situationText)
        assertNull(callbacks.poll(300, TimeUnit.MILLISECONDS))
    }

    // 검증: 새 실행의 계속하기가 기록 없을 때 asking을 보내고, 유효한 기록이 있을 때 저장된 이동 상황을 활성화하는지 확인한다.
    @Test
    fun coldContinueLoadsTheRecordAndMissingContinueAsksForNewInformation() {
        scenario = launch(continueIntent())
        callback("asking", JourneyGleoAction.CONTINUE_FUNCTION)
        waitForPhase(R.string.entry_waiting)
        assertNull(readRecord())
        closeScenario()
        val previous = seedRecord()
        scenario = launch(continueIntent())
        callback("success", JourneyGleoAction.CONTINUE_FUNCTION)
        assertContext(previous.situationText)
    }

    // 검증: 최근 이동 확인 중 추천 Intent는 asking을 반환하고 기록을 활성화하지 않으며 재생성 뒤 Callback을 반복하지 않는지 확인한다.
    @Test
    fun recommendationAsksForAnActiveJourneyAndDoesNotReplayAfterRecreation() {
        val previous = seedRecord()
        val request = Intent(JourneyGleoAction.RECOMMEND_FUNCTION)
            .setPackage(context.packageName)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        scenario = launch(request)
        val result = callback("asking", JourneyGleoAction.RECOMMEND_FUNCTION)
        assertEquals(0, JSONArray(result.getString("data")).length())
        waitForPhase(R.string.entry_confirming)
        compose.onNodeWithTag("recommendation-search-CONTEXTUAL").assertDoesNotExist()
        assertEquals(previous, readRecord())
        scenario!!.recreate()
        waitForPhase(R.string.entry_confirming)
        assertNull(callbacks.poll(300, TimeUnit.MILLISECONDS))
    }

    // 검증: 이전 이동 확인 중 새 문장을 받으면 여정을 교체하고, 명시적 이동 마치기를 저장해 새 실행의 계속하기를 거절하는지 확인한다.
    @Test
    fun newSituationSupersedesConfirmationAndExplicitEndIsPersisted() {
        val previous = seedRecord()
        scenario = launch(launcherIntent())
        waitForPhase(R.string.entry_confirming)
        sendIntent(intent("군산으로 여행 중"))
        callback("success")
        assertContext("군산으로 여행 중")
        assertTrue(readRecord()?.id != previous.id)
        compose.onNodeWithTag("home-options").performClick()
        compose.onNodeWithTag("end-journey").performClick()
        waitForPhase(R.string.entry_waiting)
        awaitRecord { it?.ended == true }
        closeScenario()
        scenario = launch(launcherIntent())
        waitForPhase(R.string.entry_waiting)
        sendIntent(continueIntent())
        callback("asking", JourneyGleoAction.CONTINUE_FUNCTION)
    }

    // 검증: 24시간 이상 경과·종료·손상 기록으로 새 실행할 때 접수 대기에 머물고 추천 요청을 노출하지 않는지 확인한다.
    @Test
    fun expiredEndedAndCorruptRecordsNeverActivateOnANewLaunch() {
        for (record in listOf(
            RecentJourney(
                "old",
                "안양으로 출근 중",
                System.currentTimeMillis() - RecentJourney.MAX_AGE_MILLIS,
            ),
            RecentJourney("ended", "군산으로 여행 중", System.currentTimeMillis(), ended = true),
            null,
        )) {
            if (record != null) {
                runBlocking { FileRecentJourneyStore(context).write(record) }
            } else {
                recentFile.writeText("{")
            }
            scenario = launch(launcherIntent())
            waitForPhase(R.string.entry_waiting)
            compose.onNodeWithTag("recommendation-search-CONTEXTUAL").assertDoesNotExist()
            closeScenario()
        }
    }

    private fun launch(intent: Intent): ActivityScenario<MainActivity> {
        recordDispatch(intent)
        val started = ActivityScenario.launch<MainActivity>(intent)
        started.onActivity { launchedIntent = Intent(it.intent) }
        return started
    }

    private fun assertInvalidEntrySurvivesRecreation() {
        scenario!!.recreate()
        waitForPhase(R.string.entry_waiting)
        scenario!!.onActivity { activity ->
            val state = ViewModelProvider(activity)[JourneyContextViewModel::class.java].state.value
            assertNull("Invalid extras must not become a restored active journey", state.active)
            assertEquals(0L, state.revision)
        }
        compose.onNodeWithTag("recommendation-search-CONTEXTUAL").assertDoesNotExist()
        assertNull(
            "Recreation must not acknowledge the rejected action again",
            callbacks.poll(300, TimeUnit.MILLISECONDS),
        )
    }

    private fun closeScenario() {
        val current = scenario ?: return
        if (current.state != Lifecycle.State.DESTROYED) {
            current.onActivity {
                // 범위: Gleo가 교체한 Intent를 테스트 실행 도구의 최초 Intent로 되돌려 ActivityScenario의 종료 추적을 맞춘다.
                it.intent = requireNotNull(launchedIntent)
                it.finishAndRemoveTask()
            }
            val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5)
            while (current.state != Lifecycle.State.DESTROYED && System.nanoTime() < deadline) {
                Thread.sleep(50)
            }
            assertEquals(Lifecycle.State.DESTROYED, current.state)
        }
        current.close()
        scenario = null
    }

    private fun seedRecord(): RecentJourney = RecentJourney(
        "seed-previous",
        "안양으로 출근 중",
        System.currentTimeMillis() - 60_000,
    ).also { runBlocking { FileRecentJourneyStore(context).write(it) } }

    private fun readRecord(): RecentJourney? = runBlocking {
        FileRecentJourneyStore(context).read()
    }
    private fun awaitRecord(predicate: (RecentJourney?) -> Boolean) {
        compose.waitUntil(5000) { runCatching { predicate(readRecord()) }.getOrDefault(false) }
    }
    private fun waitForPhase(label: Int) {
        val expected = context.getString(label)
        compose.waitUntil(10_000) {
            compose.onAllNodes(
                hasTestTag("entry-phase") and hasText(expected),
            ).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("entry-phase").assertTextEquals(expected)
    }
    private fun launcherIntent(): Intent = Intent(Intent.ACTION_MAIN)
        .setClass(context, MainActivity::class.java).addCategory(Intent.CATEGORY_LAUNCHER)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    private fun continueIntent(): Intent = Intent(
        context.packageName + "." + JourneyGleoAction.CONTINUE_FUNCTION,
    )
        .setPackage(context.packageName).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    private fun intent(text: String): Intent =
        Intent(context.packageName + "." + JourneyGleoAction.FUNCTION)
            .setPackage(context.packageName).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            .putExtra(
                GleoTransport.ACTION_PARAM,
                JSONObject().put("situationText", text).toString(),
            )

    // 전송 직전에만 호출한다. Intent 생성 시간이나 큐 대기 시작 시간을 응답 예산의 시작으로 사용하지 않는다.
    private fun recordDispatch(intent: Intent) {
        val action = requireNotNull(intent.action)
        if (action == Intent.ACTION_MAIN) return
        val function = action.removePrefix(context.packageName + ".")
        assertTrue(
            "Every external action must be tracked before dispatch: $action",
            function in listOf(
                JourneyGleoAction.FUNCTION,
                JourneyGleoAction.CONTINUE_FUNCTION,
                JourneyGleoAction.RECOMMEND_FUNCTION,
            ),
        )
        assertNull(
            "The previous action must be acknowledged before another is sent",
            pendingDispatch,
        )
        assertNull("An unexpected Callback arrived before the next action", callbacks.poll())
        pendingDispatch = ActionDispatch(function, System.nanoTime())
    }

    private fun sendIntent(intent: Intent) {
        recordDispatch(intent)
        context.startActivity(intent)
    }

    private fun callback(
        status: String,
        function: String = JourneyGleoAction.FUNCTION,
    ): JSONObject {
        val dispatch = pendingDispatch
        assertNotNull("A Callback assertion requires a recorded external action", dispatch)
        val sent = requireNotNull(dispatch)
        assertEquals(
            "The expected Callback must match the dispatched action",
            function,
            sent.function,
        )
        // 범위: 외부 Intent 전달 직전부터 테스트 BroadcastReceiver 수신까지 측정한다.
        // 콜드 Activity 시작 비용도 포함하므로 앱 내부 처리 시간만의 상한보다 엄격한 통합 응답 측정이다.
        val budgetNanos = TimeUnit.SECONDS.toNanos(7)
        val remainingNanos = (sent.sentAtNanos + budgetNanos - System.nanoTime()).coerceAtLeast(0)
        val received = callbacks.poll(remainingNanos, TimeUnit.NANOSECONDS)
        assertNotNull(
            "The external action must return a Callback within 7 seconds of dispatch",
            received,
        )
        val value = requireNotNull(received)
        assertEquals("The received Callback must have a recorded dispatch", sent, value.dispatch)
        val elapsedNanos = value.receivedAtNanos - sent.sentAtNanos
        assertTrue(
            "Callback took ${TimeUnit.NANOSECONDS.toMillis(elapsedNanos)} ms from Intent dispatch",
            elapsedNanos >= 0 && elapsedNanos < budgetNanos,
        )
        pendingDispatch = null
        return value.body.also {
            assertEquals(function, it.getString("functionName"))
            assertEquals(status, it.getString("status"))
        }
    }

    private fun data(callback: JSONObject): JSONObject =
        JSONArray(callback.getString("data")).getJSONObject(0)

    // 범위: 제목·활성 맥락·파일의 문장 일치를 확인한다. 추천 실행의 Agent 입력이나 목적지/경로 초기화까지 검사하지 않는다.
    private fun assertContext(text: String) {
        val title = hasTestTag("journey-title") and hasAnyAncestor(hasTestTag("home-header"))
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodes(title and hasText(text)).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNode(title).assertTextEquals(text)
        compose.onNodeWithTag("recommendation-panel").assertIsDisplayed()
        compose.onNodeWithTag("recommendation-search-CONTEXTUAL").assertDoesNotExist()
        compose.onNodeWithTag("recommendation-options").assertDoesNotExist()
        awaitRecord { it?.situationText == text }
        scenario!!.onActivity {
            assertEquals(
                text,
                ViewModelProvider(
                    it,
                )[JourneyContextViewModel::class.java].state.value.active?.situationText,
            )
        }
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
