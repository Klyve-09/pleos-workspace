package dev.klyves.pleos.gildongi.data.model

import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.klyves.pleos.gildongi.agent.contract.GildongiLookupRequest
import dev.klyves.pleos.gildongi.agent.contract.GildongiModelChoice
import dev.klyves.pleos.gildongi.agent.contract.GildongiSelectionOption
import dev.klyves.pleos.gildongi.agent.contract.GildongiSelectionRequest
import dev.klyves.pleos.gildongi.agent.contract.PlaceRequest
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody
import okio.Buffer
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GildongiModelAdapterTest {
    @Test
    fun jevUsesAgentCriteriaAndReturnsProviderConfidence() = runBlocking {
        val models = models { body ->
            val question = body.getJSONObject("questions").getJSONObject("selection")
            assertEquals("criteria supplied by Agent", question.getString("instructions"))
            val candidate = body.getJSONObject("state").getJSONArray("candidates").getJSONObject(0)
            assertEquals(setOf("id", "meters", "seconds"), candidate.keys().asSequence().toSet())
            assertFalse(body.toString().contains("private-name"))
            JSONObject().put("model", "fixture-jev").put(
                "answers",
                JSONObject().put(
                    "selection",
                    JSONObject()
                        .put("type", "choice").put("choice", "p0").put("confidence", 0.69),
                ),
            ).toString()
        }
        val request =
            GildongiSelectionRequest(
                PlaceRequest.CAFE,
                "criteria supplied by Agent",
                listOf(GildongiSelectionOption("p0", 500, 60, "verified candidate")),
            )
        assertEquals(GildongiModelChoice("p0", 0.69), models.select(request))
    }

    @Test
    fun claudeUsesOnlyTheAllowedLookupKindsAndPromptFromTheAgent() = runBlocking {
        val models = models { body ->
            assertEquals(
                "lookup supplied by Agent",
                body.getJSONArray("messages").getJSONObject(0).getString("content"),
            )
            val allowed = body.getJSONArray("tools").getJSONObject(0).getJSONObject("input_schema")
                .getJSONObject("properties").getJSONObject("kind").getJSONArray("enum")
            assertEquals(listOf("CAFE"), (0 until allowed.length()).map(allowed::getString))
            JSONObject().put("stop_reason", "tool_use").put(
                "content",
                JSONArray().put(
                    JSONObject()
                        .put("type", "tool_use").put("name", "find_nearby_places")
                        .put("input", JSONObject().put("kind", "CAFE")),
                ),
            ).toString()
        }
        assertEquals(
            PlaceRequest.CAFE,
            models.selectLookup(
                GildongiLookupRequest(listOf(PlaceRequest.CAFE), "lookup supplied by Agent"),
            ),
        )
    }

    private fun models(reply: (JSONObject) -> String): RecommendationModels {
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            val request = chain.request()
            assertTrue(request.url().isHttps)
            val buffer = Buffer()
            requireNotNull(request.body()).writeTo(buffer)
            Response.Builder().request(request).protocol(Protocol.HTTP_1_1).code(200).message("OK")
                .body(
                    ResponseBody.create(
                        MediaType.get("application/json"),
                        reply(JSONObject(buffer.readUtf8())),
                    ),
                ).build()
        }.build()
        return RecommendationModels(
            "fixture-key",
            "fixture-jev",
            "fixture-key",
            "fixture-claude",
            client,
        )
    }
}
