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

@RunWith(AndroidJUnit4::class)
class JourneyContextIntegrationTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private var launchedIntent: Intent? = null
    private var scenario: ActivityScenario<MainActivity>? = null
    private val recentFile get() = java.io.File(context.filesDir, FileRecentJourneyStore.FILE_NAME)
    private var backup: ByteArray? = null
    private val callbacks = LinkedBlockingQueue<JSONObject>()
    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.getStringExtra("packageName") == context.packageName) {
                callbacks.offer(JSONObject(requireNotNull(intent.getStringExtra("response"))))
            }
        }
    }

    @Before
    fun captureCallbacks() {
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

    @Test
    fun runningActivityAcceptsBareDoubleEncodedAndIndividualExtrasWithoutStaleContext() {
        scenario = launch(intent("강릉으로 가는중"))
        callback("success")
        assertContext("강릉으로 가는중")

        context.startActivity(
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
        context.startActivity(
            Intent(context.packageName + "." + JourneyGleoAction.FUNCTION)
                .setPackage(context.packageName).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                .putExtra("situationText", "  안양으로   출근중  "),
        )
        callback("success")
        assertContext("안양으로 출근중")
        compose.onNodeWithTag("about-dialog").assertDoesNotExist()
    }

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
            context.startActivity(
                intent("ignored").putExtra(GleoTransport.ACTION_PARAM, payload),
            )
            assertEquals(0, JSONArray(callback(status).getString("data")).length())
            assertContext("안양으로 출근중")
        }
        context.startActivity(intent("출근중"))
        assertEquals(originalRevision + 1, data(callback("success")).getLong("contextRevision"))
    }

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
        closeScenario()
        scenario = launch(
            Intent(JourneyGleoAction.FUNCTION).setPackage(context.packageName)
                .putExtra("situationText", "가".repeat(201)),
        )
        callback("fail")
        compose.waitForIdle()
        compose.onNodeWithTag("recommendation-search-CONTEXTUAL").assertDoesNotExist()
        closeScenario()
        scenario = launch(
            Intent(JourneyGleoAction.FUNCTION).setPackage(context.packageName)
                .putExtra("situationText", "출근중"),
        )
        assertEquals(1L, data(callback("success")).getLong("contextRevision"))
        assertContext("출근중")
    }

    @Test
    fun recreationAndLauncherDoNotReplayCallbacksButARepeatedVoiceRequestIsAccepted() {
        scenario = launch(intent("출근중"))
        val revision = data(callback("success")).getLong("contextRevision")
        assertContext("출근중")
        scenario!!.recreate()
        assertContext("출근중")
        assertNull(
            "Recreation must not replay the external action",
            callbacks.poll(300, TimeUnit.MILLISECONDS),
        )

        context.startActivity(
            Intent(Intent.ACTION_MAIN).setClass(context, MainActivity::class.java)
                .addCategory(Intent.CATEGORY_LAUNCHER).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
        assertContext("출근중")
        assertNull(callbacks.poll(300, TimeUnit.MILLISECONDS))
        context.startActivity(intent("출근중"))
        assertEquals(revision + 1, data(callback("success")).getLong("contextRevision"))
    }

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
        scenario!!.onActivity { activity ->
            val model = ViewModelProvider(activity)[JourneyContextViewModel::class.java]
            assertTrue(model.state.value.promptHandled)
            assertNull(model.claimStartupPrompt())
        }
        assertNull(callbacks.poll(300, TimeUnit.MILLISECONDS))
    }

    @Test
    fun previousRecordIsOnlyActivatedByContinueAndActiveContinueKeepsItsRevision() {
        val previous = seedRecord()
        scenario = launch(launcherIntent())
        waitForPhase(R.string.entry_confirming)
        compose.onNode(
            hasTestTag("entry-voice-help") and hasAnyAncestor(hasTestTag("map-info-overlay")),
        ).assertIsDisplayed()
        compose.onNodeWithTag("recommendation-search-CONTEXTUAL").assertDoesNotExist()
        context.startActivity(continueIntent())
        val result = callback("success", JourneyGleoAction.CONTINUE_FUNCTION)
        assertContext(previous.situationText)
        val revision = data(result).getLong("contextRevision")
        context.startActivity(continueIntent())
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
        context.startActivity(
            Intent(Intent.ACTION_MAIN).setClass(context, MainActivity::class.java)
                .addCategory(Intent.CATEGORY_LAUNCHER).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
        assertContext(previous.situationText)
        assertNull(callbacks.poll(300, TimeUnit.MILLISECONDS))
    }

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

    @Test
    fun newSituationSupersedesConfirmationAndExplicitEndIsPersisted() {
        val previous = seedRecord()
        scenario = launch(launcherIntent())
        waitForPhase(R.string.entry_confirming)
        context.startActivity(intent("군산으로 여행 중"))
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
        context.startActivity(continueIntent())
        callback("asking", JourneyGleoAction.CONTINUE_FUNCTION)
    }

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
        val started = ActivityScenario.launch<MainActivity>(intent)
        started.onActivity { launchedIntent = Intent(it.intent) }
        return started
    }

    private fun closeScenario() {
        val current = scenario ?: return
        if (current.state != Lifecycle.State.DESTROYED) {
            current.onActivity {
                // ActivityScenario matches lifecycle events to its launch Intent. Gleo replaces it.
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
        compose.waitUntil(10_000) {
            compose.onAllNodesWithTag("entry-phase").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("entry-phase").assertTextEquals(context.getString(label))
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

    private fun callback(
        status: String,
        function: String = JourneyGleoAction.FUNCTION,
    ): JSONObject {
        val started = System.nanoTime()
        val value = callbacks.poll(7, TimeUnit.SECONDS)
        assertNotNull("The external action must return a Callback within 7 seconds", value)
        assertTrue(TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started) < 7000)
        return requireNotNull(value).also {
            assertEquals(function, it.getString("functionName"))
            assertEquals(status, it.getString("status"))
        }
    }

    private fun data(callback: JSONObject): JSONObject =
        JSONArray(callback.getString("data")).getJSONObject(0)

    private fun assertContext(text: String) {
        val title = hasTestTag("journey-title") and hasAnyAncestor(hasTestTag("home-header"))
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodes(title and hasText(text)).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNode(title).assertTextEquals(text)
        compose.onNodeWithTag("recommendation-search-CONTEXTUAL").assertExists()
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
