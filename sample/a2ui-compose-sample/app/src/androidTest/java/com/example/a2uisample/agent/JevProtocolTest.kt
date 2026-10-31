package com.example.a2uisample.agent

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class JevProtocolTest {
    @Test
    fun requestUsesSystemOneNamedChoiceQuestions() {
        val state = JSONObject().put("problem", "에스프레소가 시고 18초 만에 추출돼요.")
        val request = JevProtocol.request(state, "jev-1.14.0")
        assertEquals("jev-1.14.0", request.getString("model"))
        assertEquals(state, request.getJSONObject("state"))
        val questions = request.getJSONObject("questions")
        assertEquals(setOf("topic", "method", "taste"), questions.keys().asSequence().toSet())
        questions.keys().forEach { name ->
            assertEquals("choice", questions.getJSONObject(name).getString("type"))
            assertTrue(questions.getJSONObject(name).getJSONObject("criteria").has("unknown"))
        }
        assertTrue(questions.getJSONObject("method").getJSONObject("criteria").has("coldBrew"))
        assertTrue(questions.getJSONObject("taste").getJSONObject("criteria").has("balanced"))
    }

    @Test
    fun parsesTypedDecisionsAndUnknownOptions() {
        val decision = JevProtocol.parse(jevResponse())
        assertEquals(CoffeeTopic.COFFEE, decision.topic.value)
        assertEquals(BrewMethod.ESPRESSO, decision.method.value)
        assertEquals(BrewTaste.SOUR, decision.taste.value)
        val unknown = JevProtocol.parse(jevResponse(method = BrewMethod.UNKNOWN, taste = BrewTaste.UNKNOWN))
        assertEquals(BrewMethod.UNKNOWN, unknown.method.value)
        assertEquals(BrewTaste.UNKNOWN, unknown.taste.value)
    }

    @Test
    fun rejectsMalformedChoicesDistributionsAndConfidences() {
        val mutations: List<(JSONObject) -> Unit> = listOf(
            { it.put("choice", "unrequested-option") },
            { it.put("type", "noul") },
            { it.put("confidence", 1.1) },
            { it.put("confidence", "0.9") },
            { it.remove("confidence") },
            { it.getJSONObject("probabilities").remove("flat") },
            { it.getJSONObject("probabilities").put("flat", -0.1) },
            { it.getJSONObject("probabilities").put("sour", 0.1) },
            { it.put("choice", "bitter") },
        )
        mutations.forEachIndexed { index, mutate ->
            val response = jevResponse()
            mutate(response.getJSONObject("answers").getJSONObject("taste"))
            assertTrue("Malformed case $index must be rejected", runCatching { JevProtocol.parse(response) }.isFailure)
        }
        val missing = jevResponse().apply { getJSONObject("answers").remove("topic") }
        assertTrue(runCatching { JevProtocol.parse(missing) }.isFailure)
    }

    @Test
    fun uniformProbabilitiesCannotClaimHighConfidence() {
        val response = jevResponse()
        val taste = response.getJSONObject("answers").getJSONObject("taste")
        taste.put("confidence", 1.0)
        val probabilities = taste.getJSONObject("probabilities")
        probabilities.keys().forEach { probabilities.put(it, 1.0 / BrewTaste.entries.size) }
        assertEquals(0.0, JevProtocol.parse(response).taste.confidence, 1e-6)
    }
}

internal fun jevResponse(
    topic: CoffeeTopic = CoffeeTopic.COFFEE,
    method: BrewMethod = BrewMethod.ESPRESSO,
    taste: BrewTaste = BrewTaste.SOUR,
): JSONObject {
    fun <T : JevOption> answer(options: List<T>, selected: T): JSONObject =
        JSONObject()
            .put("type", "choice")
            .put("choice", selected.id)
            .put("confidence", (0.95 - 1.0 / options.size) / (1.0 - 1.0 / options.size))
            .put("probabilities", JSONObject(options.associate {
                it.id to if (it == selected) 0.95 else 0.05 / (options.size - 1)
            }))
    return JSONObject()
        .put("model", "jev-1.14.0")
        .put("answers", JSONObject()
            .put("topic", answer(CoffeeTopic.entries, topic))
            .put("method", answer(BrewMethod.entries, method))
            .put("taste", answer(BrewTaste.entries, taste)))
        .put("usage", JSONObject().put("input_tokens", 100).put("output_tokens", 10))
}
