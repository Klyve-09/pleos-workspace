package com.example.a2uisample.agent

import androidx.a2ui.compose.runtime.A2uiMessageParser
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class JevCoffeeUiTest {
    @Test
    fun everySupportedMethodAndTasteProducesValidLocalizedA2ui() {
        listOf("en", "ko").forEach { language ->
            val ui = JevCoffeeUi(localizedResources(language))
            BrewMethod.entries.filter { it != BrewMethod.UNKNOWN }.forEach { method ->
                BrewTaste.entries.filter { it != BrewTaste.UNKNOWN }.forEach { taste ->
                    val messages = ui.diagnose(method, taste, 28)
                    messages.forEach { A2uiMessageParser().parse(it) }
                    assertTrue(messages.last().contains("updateComponents"))
                    assertFalse(messages.any { it.contains("@string/") })
                    assertTrue(messages.last().contains(if (language == "ko") "커피 추출 도우미" else "Brew troubleshooter"))
                    val components = JSONObject(messages.last()).getJSONObject("updateComponents").getJSONArray("components")
                    val nodes = (0 until components.length()).map { components.getJSONObject(it) }
                    val ids = nodes.map { it.getString("id") }
                    assertEquals(ids.size, ids.toSet().size)
                    nodes.forEachIndexed { index, node ->
                        val children = node.optJSONArray("children")
                        val references = buildList {
                            node.optString("child").takeIf { it.isNotEmpty() }?.let(::add)
                            if (children != null) repeat(children.length()) { add(children.getString(it)) }
                        }
                        references.forEach { assertTrue("Missing or out-of-order $it", ids.indexOf(it) > index) }
                    }
                }
            }
        }
    }
}
