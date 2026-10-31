package com.example.a2uisample.agent

import androidx.a2ui.compose.runtime.A2uiMessageParser
import androidx.a2ui.model.protocol.A2uiClientEventMessage
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class JevAgentTest {
    @Test
    fun startIsLocalAndBlankInputDoesNotCallJev() = runBlocking {
        var calls = 0
        val agent = JevAgent(localizedResources("ko"), JevDecisionProvider { calls++; decision() })
        val start = agent.connect().toList()
        assertTrue(start.any { it.contains("커피 추출 도우미") })
        val blank = turn(agent, "describeProblem", mapOf("problem" to "  "))
        assertTrue(blank.last().contains("문제점을 입력"))
        assertEquals(0, calls)
    }

    @Test
    fun classifiesDescriptionAndUsesLatestExplicitFeedback() = runBlocking {
        val states = mutableListOf<JSONObject>()
        val agent = JevAgent(localizedResources("ko"), JevDecisionProvider { state ->
            states += JSONObject(state.toString())
            decision()
        })
        val diagnosis = turn(agent, "describeProblem", mapOf("problem" to "에스프레소가 시고 18초에 추출돼요."))
        assertTrue(diagnosis.last().contains("과소 추출 가능성"))
        assertTrue(diagnosis.last().contains("분쇄도를 한 단계 곱게"))
        val finished = turn(agent, "reportResult", mapOf("taste" to listOf("balanced"), "shotTime" to 28))
        assertTrue(finished.last().contains("달고 균형 잡혔어요"))
        assertFalse(finished.last().contains("\"id\": \"result_send\""))
        assertEquals("espresso", states.last().getString("confirmed_method"))
        assertEquals("reportResult", states.last().getJSONObject("current_event").getString("name"))
        assertEquals(1, states.last().getJSONArray("recent_turns").length())
        (diagnosis + finished).forEach { A2uiMessageParser().parse(it) }
    }

    @Test
    fun uncertainDescriptionAsksForDetailsAndSelectionsAreAuthoritative() = runBlocking {
        val uncertain = decision(method = BrewMethod.UNKNOWN, taste = BrewTaste.UNKNOWN).copy(
            topic = JevChoice(CoffeeTopic.COFFEE, 0.3),
        )
        val agent = JevAgent(localizedResources("ko"), JevDecisionProvider { uncertain })
        val clarify = turn(agent, "describeProblem", mapOf("problem" to "커피 맛이 이상해요."))
        assertTrue(clarify.last().contains("method_picker"))
        assertTrue(clarify.last().contains("taste_picker"))
        val diagnosed = turn(agent, "answerQuestions", mapOf("method" to listOf("pourOver"), "taste" to listOf("bitter")))
        assertTrue(diagnosed.last().contains("핸드 드립 추출 팁"))
        assertTrue(diagnosed.last().contains("분쇄도를 조금 굵게"))
        assertFalse(diagnosed.last().contains("shot_time_slider"))
    }

    @Test
    fun localizedErrorsDoNotAddFailedTurnsToSession() = runBlocking {
        val states = mutableListOf<JSONObject>()
        var failure: Exception? = JevApiException(401)
        val agent = JevAgent(localizedResources("ko"), JevDecisionProvider { state ->
            states += JSONObject(state.toString())
            failure?.let { throw it }
            decision()
        })
        val context = mapOf("problem" to "에스프레소가 셔요.")
        assertTrue(turn(agent, "describeProblem", context).last().contains("Jev API 오류 401"))
        failure = IOException("fixture")
        assertTrue(turn(agent, "describeProblem", context).last().contains("네트워크 연결"))
        failure = IllegalArgumentException("invalid fixture")
        assertTrue(turn(agent, "describeProblem", context).last().contains("Jev 응답을 처리하지 못했습니다"))
        failure = null
        turn(agent, "describeProblem", context)
        assertTrue(states.all { it.getJSONArray("recent_turns").length() == 0 })
    }

    @Test
    fun historyIsBoundedAndStartOverClearsItWithoutCallingProvider() = runBlocking {
        val states = mutableListOf<JSONObject>()
        val agent = JevAgent(localizedResources("en"), JevDecisionProvider { state ->
            states += JSONObject(state.toString())
            decision()
        })
        turn(agent, "describeProblem", mapOf("problem" to "Sour espresso"))
        repeat(8) { turn(agent, "reportResult", mapOf("taste" to listOf("sour"))) }
        assertTrue(states.all { it.getJSONArray("recent_turns").length() <= 6 })
        assertEquals(6, states.last().getJSONArray("recent_turns").length())
        val calls = states.size
        turn(agent, "startOver")
        assertEquals(calls, states.size)
        turn(agent, "describeProblem", mapOf("problem" to "My coffee is watery"))
        assertEquals(0, states.last().getJSONArray("recent_turns").length())
        assertEquals("unknown", states.last().getString("confirmed_method"))
        assertEquals("My coffee is watery", states.last().getString("problem"))
    }

    @Test
    fun unrelatedInputReturnsProblemField() = runBlocking {
        val agent = JevAgent(localizedResources("ko"), JevDecisionProvider { decision(topic = CoffeeTopic.OTHER) })
        val messages = turn(agent, "describeProblem", mapOf("problem" to "내일 날씨"))
        assertTrue(messages.any { it.contains("커피 추출을 도와드릴 수 있어요") })
        assertTrue(messages.last().contains("problem_field"))
    }

    @Test
    fun cancelledTurnDoesNotCommitSession() = runBlocking {
        val started = CompletableDeferred<Unit>()
        var shouldSuspend = true
        var captured: JSONObject? = null
        val agent = JevAgent(localizedResources("ko"), JevDecisionProvider { state ->
            if (shouldSuspend) {
                started.complete(Unit)
                awaitCancellation()
            }
            captured = state
            decision()
        })
        val job = launch { turn(agent, "describeProblem", mapOf("problem" to "cancel this")) }
        started.await()
        job.cancelAndJoin()
        shouldSuspend = false
        turn(agent, "describeProblem", mapOf("problem" to "new description"))
        assertEquals(0, captured!!.getJSONArray("recent_turns").length())
        assertEquals("new description", captured!!.getString("problem"))
    }

    private fun decision(
        topic: CoffeeTopic = CoffeeTopic.COFFEE,
        method: BrewMethod = BrewMethod.ESPRESSO,
        taste: BrewTaste = BrewTaste.SOUR,
    ): JevDecision = JevProtocol.parse(jevResponse(topic, method, taste))

    private suspend fun turn(agent: Agent, name: String, context: Map<String, Any?> = emptyMap()): List<String> =
        agent.respondTo(A2uiClientEventMessage(name, SURFACE_ID, "test_button", 0L, context)).toList()
}
