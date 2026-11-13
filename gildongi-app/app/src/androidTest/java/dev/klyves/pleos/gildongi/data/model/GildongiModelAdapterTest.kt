package dev.klyves.pleos.gildongi.data.model

import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.klyves.pleos.gildongi.agent.contract.GildongiLookupRequest
import dev.klyves.pleos.gildongi.agent.contract.GildongiModelChoice
import dev.klyves.pleos.gildongi.agent.contract.GildongiSelectionOption
import dev.klyves.pleos.gildongi.agent.contract.GildongiSelectionRequest
import dev.klyves.pleos.gildongi.agent.contract.PlacePoint
import dev.klyves.pleos.gildongi.agent.contract.PlaceRequest
import dev.klyves.pleos.gildongi.agent.contract.RecommendationPlace
import dev.klyves.pleos.gildongi.agent.contract.RoadEstimate
import dev.klyves.pleos.gildongi.agent.contract.VerifiedPlace
import dev.klyves.pleos.gildongi.agent.policy.GildongiSelectionPolicy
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import timber.log.Timber

// 범위: 실제 Jev·Claude 어댑터의 JSON 요청/응답 변환을 고정 HTTP 200 응답으로 검사한다.
// 실제 인증·모델 응답·운영 클라이언트 설정은 검증하지 않는다.
@RunWith(AndroidJUnit4::class)
class GildongiModelAdapterTest {
    // 검증: Agent의 선택 기준과 후보 ID·거리·시간을 요청에 넣고 Jev 응답의 선택 ID·확신도 0.69를 그대로 반환한다.
    // 범위: 확신도 0.70 수락 기준은 Agent 정책 책임이며 이 어댑터 테스트는 추천 수락 여부를 검사하지 않는다.
    @Test
    fun jevUsesAgentCriteriaAndReturnsProviderConfidence() = runBlocking {
        val models = models { body ->
            val question = body.getJSONObject("questions").getJSONObject("selection")
            assertEquals("criteria supplied by Agent", question.getString("instructions"))
            val candidate = body.getJSONObject("state").getJSONArray("candidates").getJSONObject(0)
            assertEquals(setOf("id", "meters", "seconds"), candidate.keys().asSequence().toSet())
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

    // 검증: 장소명·주소·공급자 ID·좌표가 있는 실제 후보 계약을 정책→어댑터로 전달해
    // HTTP 본문 전체에 해당 정보가 없고 임시 ID·검증된 거리/시간만 포함되는지 확인한다.
    @Test
    fun selectionPolicyKeepsPrivatePlaceDetailsOutOfTheJevBody() = runBlocking {
        val point = PlacePoint(37.1234567, 127.7654321)
        val approach = PlacePoint(37.2345678, 127.8765432)
        val place = RecommendationPlace(
            "private-place-id",
            "private-name",
            "private-address",
            point,
            approach,
            "private-provider-id",
        )
        val request = GildongiSelectionPolicy.request(
            PlaceRequest.CAFE,
            listOf(VerifiedPlace(place, RoadEstimate(500, 60), null, PlaceRequest.CAFE)),
        )
        val models = models { body ->
            val encoded = body.toString()
            val privateValues = listOf(
                place.id,
                place.name,
                place.address,
                requireNotNull(place.providerId),
                point.latitude.toString(),
                point.longitude.toString(),
                approach.latitude.toString(),
                approach.longitude.toString(),
            )
            privateValues.forEach { value ->
                assertFalse("Private place value leaked: $value", encoded.contains(value))
            }
            val candidates = body.getJSONObject("state").getJSONArray("candidates")
            assertEquals(1, candidates.length())
            val candidate = candidates.getJSONObject(0)
            assertEquals(setOf("id", "meters", "seconds"), candidate.keys().asSequence().toSet())
            assertEquals("p0", candidate.getString("id"))
            assertEquals(500, candidate.getInt("meters"))
            assertEquals(60, candidate.getInt("seconds"))
            JSONObject().put("model", "fixture-jev").put(
                "answers",
                JSONObject().put(
                    "selection",
                    JSONObject().put("type", "choice").put("choice", "p0").put("confidence", 0.9),
                ),
            ).toString()
        }
        assertEquals(GildongiModelChoice("p0", 0.9), models.select(request))
    }

    // 검증: 비행사 후보도 비교용 행사 우선순위 0을 전달하되 실제 행사 날짜를 만들어 넣지 않는다.
    @Test
    fun nonEventCandidatesCarryAnExplicitPriorityWithoutInventingEventDates() = runBlocking {
        val point = PlacePoint(35.991, 126.712)
        val place = RecommendationPlace("fixture", "fixture", "", point, point, "fixture")
        val request = GildongiSelectionPolicy.request(
            PlaceRequest.CONTEXTUAL,
            listOf(
                VerifiedPlace(place, RoadEstimate(48, 11), null, PlaceRequest.CAFE, true),
            ),
        )
        val models = models { body ->
            val candidate = body.getJSONObject("state").getJSONArray("candidates").getJSONObject(0)
            assertEquals(0, candidate.getInt("eventDayPriority"))
            assertFalse(candidate.has("daysUntilEvent"))
            assertEquals("CAFE", candidate.getString("category"))
            assertTrue(candidate.getBoolean("matchesContext"))
            assertEquals(48, candidate.getInt("meters"))
            assertEquals(11, candidate.getInt("seconds"))
            JSONObject().put("model", "fixture-jev").put(
                "answers",
                JSONObject().put(
                    "selection",
                    JSONObject().put("type", "choice").put("choice", "p0").put("confidence", 0.9),
                ),
            ).toString()
        }
        assertEquals(GildongiModelChoice("p0", 0.9), models.select(request))
    }

    // 검증: 진단 로그는 허용한 임시 ID·확률만 남기며 공급자의 알 수 없는 선택 문자열·확률 키를 노출하지 않는다.
    @Test
    fun jevDiagnosticsOnlyLogAllowedChoiceIdsAndProbabilities() = runBlocking {
        val messages = mutableListOf<String>()
        val tree = object : Timber.Tree() {
            override fun log(priority: Int, tag: String?, message: String, t: Throwable?) {
                if (tag == "GildongiRecommendation") messages += message
            }
        }
        Timber.plant(tree)
        try {
            for (choice in listOf("p0", "untrusted-choice-text")) {
                val models = models {
                    JSONObject().put("model", "fixture-jev").put(
                        "answers",
                        JSONObject().put(
                            "selection",
                            JSONObject().put("type", "choice").put("choice", choice)
                                .put("confidence", 0.9).put(
                                    "probabilities",
                                    JSONObject().put("p0", 0.9).put("none", 0.1)
                                        .put("untrusted-probability-key", 0.5),
                                ),
                        ),
                    ).toString()
                }
                val request = GildongiSelectionRequest(
                    PlaceRequest.CAFE,
                    "Select a verified candidate",
                    listOf(GildongiSelectionOption("p0", 500, 60, "verified candidate")),
                )
                assertEquals(GildongiModelChoice(choice, 0.9), models.select(request))
            }
            val decisions = messages.filter { it.startsWith("jevConfidence=") }
            assertEquals(2, decisions.size)
            assertTrue(decisions[0].contains("jevChoice=p0"))
            assertTrue(decisions[1].contains("jevChoice=invalid"))
            assertTrue(decisions.all { it.contains("\"p0\":0.9") })
            assertTrue(decisions.all { it.contains("\"none\":0.1") })
            assertFalse(messages.any { it.contains("untrusted-choice-text") })
            assertFalse(messages.any { it.contains("untrusted-probability-key") })
        } finally {
            Timber.uproot(tree)
        }
    }

    // 검증: Agent가 준 조회 문장·허용 유형 CAFE를 도구 스키마에 넣고 단일 정상 tool_use 응답을 CAFE로 해석한다.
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

    // 검증: Claude의 허용되지 않은 유형·추가 인수·다른 도구명·여러 도구 호출·일반 응답은 조회로 실행하지 않는다.
    @Test
    fun claudeRejectsResponsesOutsideTheAllowedLookupContract() = runBlocking {
        fun tool(input: JSONObject = JSONObject().put("kind", "CAFE")) = JSONObject()
            .put("type", "tool_use").put("name", "find_nearby_places").put("input", input)
        fun response(vararg tools: JSONObject) = JSONObject().put("stop_reason", "tool_use")
            .put("content", JSONArray(tools.toList()))
        val invalid = linkedMapOf(
            "허용하지 않은 유형" to response(tool(JSONObject().put("kind", "LODGING"))),
            "추가 인수" to response(tool(JSONObject().put("kind", "CAFE").put("radius", 999))),
            "잘못된 도구명" to response(tool().put("name", "change_destination")),
            "여러 도구 호출" to response(tool(), tool()),
            "일반 응답" to response(tool()).put("stop_reason", "end_turn"),
            "잘못된 인수 타입" to response(tool(JSONObject().put("kind", 1))),
            "인수 누락" to response(tool(JSONObject())),
        )
        val request = GildongiLookupRequest(listOf(PlaceRequest.CAFE), "lookup supplied by Agent")
        for ((reason, reply) in invalid) {
            assertNull(reason, models { reply.toString() }.selectLookup(request))
        }
    }

    private fun models(reply: (JSONObject) -> String): RecommendationModels {
        // 범위: 네트워크 전송 전에 응답을 만든다. URL 호스트·인증 헤더와 기본 클라이언트의
        // 4초 제한·재시도/리다이렉트 금지는 이 helper에서 단언하지 않는다.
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
