package dev.klyves.pleos.gildongi

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.klyves.pleos.gildongi.integration.gleo.JourneyGleoAction
import dev.klyves.pleos.gleo.GleoTransport
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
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
    private var scenario: ActivityScenario<MainActivity>? = null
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
        scenario?.close()
        context.unregisterReceiver(receiver)
    }

    @Test
    fun schemaAndColdActivityApplyTheSameTextToTitleAndRecommendationContext() {
        val schema =
            JSONObject(context.assets.open("schema.json").bufferedReader().use { it.readText() })
        assertEquals(context.packageName, schema.getString("packageName"))
        assertEquals("길동이", schema.getString("invokeWord"))
        val function = schema.getJSONArray("actionCalls").getJSONObject(0).getJSONObject("function")
        assertEquals(JourneyGleoAction.FUNCTION, function.getString("name"))
        assertEquals("activity", function.getString("component"))
        scenario = ActivityScenario.launch(intent("강릉으로 가는중"))
        val result = callback("success")
        assertEquals("강릉으로 가는중", data(result).getString("situationText"))
        assertEquals("context_received", data(result).getString("recommendationState"))
        assertContext("강릉으로 가는중")
        compose.onNodeWithTag("recommendation-card").assertDoesNotExist()
    }

    @Test
    fun runningActivityAcceptsBareDoubleEncodedAndIndividualExtrasWithoutStaleContext() {
        scenario = ActivityScenario.launch(intent("강릉으로 가는중"))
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
        scenario = ActivityScenario.launch(intent("안양으로 출근중"))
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
        scenario = ActivityScenario.launch(
            Intent(context.packageName + "." + JourneyGleoAction.FUNCTION)
                .setPackage(context.packageName).putExtra("situationText", 17),
        )
        callback("fail")
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodesWithTag("journey-title").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("recommendation-context").assertDoesNotExist()
        scenario!!.close()
        scenario = ActivityScenario.launch(
            Intent(JourneyGleoAction.FUNCTION).setPackage(context.packageName)
                .putExtra("situationText", "가".repeat(201)),
        )
        callback("fail")
        compose.waitForIdle()
        compose.onNodeWithTag("recommendation-context").assertDoesNotExist()
        scenario!!.close()
        scenario = ActivityScenario.launch(
            Intent(JourneyGleoAction.FUNCTION).setPackage(context.packageName)
                .putExtra("situationText", "출근중"),
        )
        assertEquals(1L, data(callback("success")).getLong("contextRevision"))
        assertContext("출근중")
    }

    @Test
    fun recreationAndLauncherDoNotReplayCallbacksButARepeatedVoiceRequestIsAccepted() {
        scenario = ActivityScenario.launch(intent("출근중"))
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

    private fun intent(text: String): Intent =
        Intent(context.packageName + "." + JourneyGleoAction.FUNCTION)
            .setPackage(context.packageName).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            .putExtra(
                GleoTransport.ACTION_PARAM,
                JSONObject().put("situationText", text).toString(),
            )

    private fun callback(status: String): JSONObject {
        val started = System.nanoTime()
        val value = callbacks.poll(7, TimeUnit.SECONDS)
        assertNotNull("The external action must return a Callback within 7 seconds", value)
        assertTrue(TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started) < 7000)
        return requireNotNull(value).also {
            assertEquals(JourneyGleoAction.FUNCTION, it.getString("functionName"))
            assertEquals(status, it.getString("status"))
        }
    }

    private fun data(callback: JSONObject): JSONObject =
        JSONArray(callback.getString("data")).getJSONObject(0)

    private fun assertContext(text: String) {
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodesWithTag("journey-title").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("journey-title").assertTextEquals(text)
        compose.onNodeWithTag("recommendation-context").assertTextEquals(text)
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
