package dev.pleosws.gleosample

import android.content.Intent
import android.content.pm.PackageManager
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.pleosws.gleosample.gleo.GleoContract
import dev.pleosws.gleosample.radio.CallbackMode
import dev.pleosws.gleosample.radio.RadioActions
import dev.pleosws.gleosample.radio.RadioStore
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ActionContractTest {
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val store get() = RadioStore(context)

    @Before fun resetSampleFixture() {
        store.reset()
        store.setMode(CallbackMode.SILENT)
    }

    @After fun restoreSampleFixture() { store.reset() }

    @Test fun schemaFunctionsResolveToTheDocumentedAndroidComponents() {
        val schema = JSONObject(context.assets.open("schema.json").bufferedReader().use { it.readText() })
        assertEquals(context.packageName, schema.getString("packageName"))
        assertEquals(3, schema.getJSONArray("actionCalls").length())
        val functions = schema.getJSONArray("actionCalls")
        for (index in 0 until functions.length()) {
            val function = functions.getJSONObject(index).getJSONObject("function")
            val name = function.getString("name")
            for (raw in listOf(name, context.packageName + "." + name)) {
                val intent = Intent(raw).setPackage(context.packageName)
                @Suppress("DEPRECATION")
                if (function.getString("component") == "activity") {
                    assertNotNull(raw, context.packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY))
                } else {
                    assertFalse(raw, context.packageManager.queryBroadcastReceivers(intent, 0).isEmpty())
                }
            }
        }
    }

    @Test fun namespacedBroadcastChangesStateAndProducesAWellFormedCallback() {
        sendBroadcast(RadioActions.SWITCH_BAND, """{"band":"AM"}""", namespaced = true)
        val event = awaitEvent(RadioActions.SWITCH_BAND)
        assertEquals("AM", store.state().band.name)
        assertTrue(event.getBoolean("callbackDispatched"))
        assertTrue(event.getLong("elapsedMs") < 7000)
        val callback = event.getJSONObject("callback")
        assertEquals(RadioActions.SWITCH_BAND, callback.getString("functionName"))
        assertEquals("success", callback.getString("status"))
        assertEquals("silent", callback.getString("mode"))
        assertEquals("AM", JSONArray(callback.getString("data")).getJSONObject(0).getString("frequencyBand"))
    }

    @Test fun bareBroadcastWithIndividualExtrasSupportsTheAlternateDocumentedTransport() {
        context.sendBroadcast(Intent(RadioActions.PLAY_FREQUENCY).setPackage(context.packageName)
            .putExtra("frequency", 91900.0))
        awaitEvent(RadioActions.PLAY_FREQUENCY)
        assertEquals(91.9, store.state().frequency, .0001)
        assertTrue(store.state().playing)
    }

    @Test fun doubleEncodedActionParametersAreDecodedForActivityRequests() {
        val intent = Intent(context.packageName + "." + RadioActions.SEARCH_STATION)
            .setPackage(context.packageName).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            .putExtra(GleoContract.ACTION_PARAM, JSONObject.quote("""{"searchTerm":"드라이브"}"""))
        ActivityScenario.launch<MainActivity>(intent).use {
            val event = awaitEvent(RadioActions.SEARCH_STATION)
            assertEquals("success", event.getString("status"))
            assertEquals("드라이브", store.state().searchTerm)
        }
    }

    @Test fun malformedParametersFailAndMissingParametersAskWithoutMutatingState() {
        val original = store.state()
        sendBroadcast(RadioActions.SWITCH_BAND, "{")
        assertEquals("fail", awaitEvent(RadioActions.SWITCH_BAND).getString("status"))
        assertEquals(original, store.state())
        val before = store.diagnostics().getLong("sequence")
        sendBroadcast(RadioActions.SWITCH_BAND, "{}")
        assertEquals("asking", awaitEvent(RadioActions.SWITCH_BAND, before).getString("status"))
        assertEquals(original, store.state())
    }

    @Test fun nonFiniteNumericExtrasProduceAFailureInsteadOfCrashingTheReceiver() {
        context.sendBroadcast(Intent(RadioActions.PLAY_FREQUENCY).setPackage(context.packageName)
            .putExtra("frequency", Double.NaN))
        assertEquals("fail", awaitEvent(RadioActions.PLAY_FREQUENCY).getString("status"))
        assertFalse(store.state().playing)
    }

    @Test fun recreatingAnExternalActivityDoesNotRepeatTheActionOrCallback() {
        val intent = Intent(RadioActions.SEARCH_STATION).setPackage(context.packageName)
            .putExtra(GleoContract.ACTION_PARAM, """{"searchTerm":"뉴스"}""")
        ActivityScenario.launch<MainActivity>(intent).use { scenario ->
            val event = awaitEvent(RadioActions.SEARCH_STATION)
            assertEquals("asking", event.getString("status"))
            val before = store.diagnostics().getLong("sequence")
            scenario.recreate()
            InstrumentationRegistry.getInstrumentation().waitForIdleSync()
            assertEquals(before, store.diagnostics().getLong("sequence"))
            assertEquals("뉴스", store.state().searchTerm)
        }
    }

    private fun sendBroadcast(action: String, payload: String, namespaced: Boolean = false) {
        context.sendBroadcast(Intent(if (namespaced) context.packageName + "." + action else action)
            .setPackage(context.packageName).putExtra(GleoContract.ACTION_PARAM, payload))
    }

    private fun awaitEvent(function: String, after: Long = 0): JSONObject {
        val deadline = android.os.SystemClock.elapsedRealtime() + 5000
        while (android.os.SystemClock.elapsedRealtime() < deadline) {
            val event = store.events().optJSONObject(0)
            if (event != null && event.optString("functionName") == function && event.optLong("id") > after) {
                return event
            }
            Thread.sleep(25)
        }
        throw AssertionError("Timed out waiting for " + function + ": " + store.diagnostics())
    }
}
