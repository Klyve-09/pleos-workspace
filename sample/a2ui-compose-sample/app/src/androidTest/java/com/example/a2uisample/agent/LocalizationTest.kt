package com.example.a2uisample.agent

import android.content.res.Configuration
import android.content.res.Resources
import androidx.a2ui.compose.runtime.A2uiMessageParser
import androidx.a2ui.model.protocol.A2uiClientEventMessage
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.a2uisample.R
import java.util.Locale
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LocalizationTest {
    @Test
    fun koreanStartScreenTranslatesTextAndPreservesActionBindings() {
        val examples = TroubleshooterExamples(localizedResources("ko-KR"))
        val messages = JSONArray(examples.start)
        val data = messages.getJSONObject(0).getJSONObject("updateDataModel").getJSONObject("value")
        assertEquals("커피 맛에 어떤 문제가 있나요? 추출 방법도 함께 알려 주세요.", data.getString("prompt"))
        val components = messages.getJSONObject(1).getJSONObject("updateComponents").getJSONArray("components")
        assertEquals("커피 추출 도우미", components.byId("title").getString("text"))
        assertEquals("어떤 점이 문제인가요?", components.byId("problem_field").getString("label"))
        assertEquals("진단하기", components.byId("problem_send_label").getString("text"))
        val event = components.byId("problem_send").getJSONObject("action").getJSONObject("event")
        assertEquals("describeProblem", event.getString("name"))
        assertEquals("/problem", event.getJSONObject("context").getJSONObject("problem").getString("path"))
    }

    @Test
    fun englishAndUnsupportedLocalesUseEnglishResources() {
        listOf("en-US", "fr-FR").forEach { language ->
            val resources = localizedResources(language)
            assertEquals("English", resources.getString(R.string.agent_response_language))
            assertTrue(TroubleshooterExamples(resources).start.contains("Brew troubleshooter"))
            assertEquals("Claude API error 401. Check ANTHROPIC_API_KEY in local.properties and logcat.",
                resources.getString(R.string.error_claude_api, 401))
        }
    }

    @Test
    fun systemPromptUsesSelectedLanguageAndLocalizedExamples() {
        listOf("en", "ko").forEach { language ->
            val resources = localizedResources(language)
            val examples = TroubleshooterExamples(resources)
            val prompt = troubleshooterPrompt("{}", examples, resources)
            assertTrue(prompt.contains("Write ALL user-visible text in ${resources.getString(R.string.agent_response_language)}"))
            assertTrue(prompt.contains(examples.diagnose))
            assertTrue(prompt.contains(resources.getString(R.string.action_start_over)))
            assertFalse(prompt.contains("@string/"))
            if (language == "ko") {
                assertFalse(prompt.contains("Brew troubleshooter"))
                assertTrue(prompt.contains("과소 추출"))
            }
        }
    }

    @Test
    fun koreanOfflineOrderKeepsWorkingThroughSweetnessCheckoutAndRestart() = runBlocking {
        val agent = FakeAgent(localizedResources("ko"))
        val parser = A2uiMessageParser()
        val allMessages = mutableListOf<String>()
        val start = agent.connect().toList().also { allMessages += it }
        val startComponents = JSONObject(start.last()).getJSONObject("updateComponents").getJSONArray("components")
        assertEquals("커피 주문", startComponents.byId("title").getString("text"))
        val options = startComponents.byId("type_picker").getJSONArray("options")
        assertEquals("따뜻한", options.getJSONObject(0).getString("label"))
        assertEquals("hot", options.getJSONObject(0).getString("value"))
        assertEquals("cold", options.getJSONObject(1).getString("value"))

        val context = mapOf("type" to listOf("cold"), "addIns" to listOf("sweetener", "ice"), "sweetness" to 3, "toGo" to true)
        suspend fun turn(type: String): List<String> =
            agent.respondTo(A2uiClientEventMessage(type, SURFACE_ID, "test_button", 0L, context))
                .toList().also { allMessages += it }

        turn("chooseType")
        val sweetness = JSONObject(turn("chooseAddIns").last()).getJSONObject("updateComponents").getJSONArray("components")
        assertEquals("단맛", sweetness.byId("sweetness_slider").getString("label"))
        val checkout = JSONObject(turn("chooseSweetness").last()).getJSONObject("updateComponents").getJSONArray("components")
        assertEquals("포장", checkout.byId("to_go_checkbox").getString("label"))
        assertEquals("주문하기", checkout.byId("order_button_label").getString("text"))
        val placed = turn("placeOrder")
        val summary = placed.map(::JSONObject).mapNotNull { it.optJSONObject("updateDataModel") }
            .single { it.optString("path") == "/summary" }.getString("value")
        assertTrue(summary.contains("차가운 커피"))
        assertTrue(summary.contains("감미료 (3/5)"))
        assertTrue(summary.contains("얼음"))
        assertTrue(summary.contains("포장"))
        val restarted = JSONObject(turn("startOver").last()).getJSONObject("updateComponents").getJSONArray("components")
        assertEquals("다음", restarted.byId("type_next_label").getString("text"))
        allMessages.forEach { parser.parse(it) }
    }

    private fun JSONArray.byId(id: String): JSONObject =
        (0 until length()).map { getJSONObject(it) }.single { it.getString("id") == id }
}

internal fun localizedResources(languageTag: String): Resources {
    val context = InstrumentationRegistry.getInstrumentation().targetContext
    val configuration = Configuration(context.resources.configuration).apply {
        setLocale(Locale.forLanguageTag(languageTag))
    }
    return context.createConfigurationContext(configuration).resources
}
