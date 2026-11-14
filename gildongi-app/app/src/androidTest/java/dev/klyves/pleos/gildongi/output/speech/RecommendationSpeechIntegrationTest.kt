package dev.klyves.pleos.gildongi.output.speech

import android.content.res.Configuration
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.klyves.pleos.gildongi.agent.contract.GildongiJourneySession
import dev.klyves.pleos.gildongi.agent.contract.PlacePoint
import dev.klyves.pleos.gildongi.agent.contract.PlaceRequest
import dev.klyves.pleos.gildongi.agent.contract.RecommendationPlace
import dev.klyves.pleos.gildongi.agent.contract.RecommendationStatus
import dev.klyves.pleos.gildongi.agent.contract.RoadEstimate
import dev.klyves.pleos.gildongi.agent.contract.VerifiedPlace
import dev.klyves.pleos.gildongi.context.engine.TripContextEngine
import dev.klyves.pleos.gildongi.context.journey.JourneyEntryState
import dev.klyves.pleos.gildongi.context.model.TripJourney
import dev.klyves.pleos.gildongi.context.model.TripSnapshot
import dev.klyves.pleos.gildongi.output.navigation.GildongiNavigationState
import dev.klyves.pleos.gildongi.output.recommendation.RecommendationCard
import dev.klyves.pleos.gildongi.output.recommendation.RecommendationCardEntry
import dev.klyves.pleos.gildongi.output.recommendation.RecommendationOutput
import dev.klyves.pleos.kakaonavi.NavigationAudioFixture
import dev.klyves.pleos.kakaonavi.NavigationState
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

// 실제 Android 리소스·SpeechController를 사용하고 TTS 출력만 기록으로 대체한다.
// 장소 조회·실제 차량/지도·물리 스피커 청취를 검증하는 시험은 아니다.
@RunWith(AndroidJUnit4::class)
class RecommendationSpeechIntegrationTest {
    @Test
    fun automaticVehicleAdviceWaitsForGuidanceAudioAndRouting() {
        val navigation = MutableStateFlow(GildongiNavigationState())
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        val controller = GildongiRecommendationSpeechController(
            InstrumentationRegistry.getInstrumentation().targetContext,
            scope,
            navigation,
            MutableStateFlow(
                TripContextEngine.State(TripSnapshot(TripJourney.from(JourneyEntryState()))),
            ),
            { MutableStateFlow(RecommendationOutput()) },
            { true },
            object : GildongiSpeechOutput {
                override fun speakRecommendation(
                    text: String,
                    fromGleo: Boolean,
                    stillAllowed: () -> Boolean,
                ) = Unit
                override fun stopSpeech() = Unit
            },
        )
        try {
            for ((phase, playing, expected) in listOf(
                Triple(NavigationState.Phase.READY, false, true),
                Triple(NavigationState.Phase.ROUTING, false, false),
                Triple(NavigationState.Phase.GUIDING, true, false),
                Triple(NavigationState.Phase.GUIDING, null, false),
                Triple(NavigationState.Phase.GUIDING, false, true),
                Triple(NavigationState.Phase.ERROR, false, true),
            )) {
                navigation.value =
                    navigation.value.copy(navigation = NavigationAudioFixture.state(phase, playing))
                assertEquals(expected, controller.canAnnounceVehicleAdvice())
            }
        } finally {
            scope.cancel()
        }
    }

    // 읽어주기와 Gleo 응답이 같은 문장을 쓰고, 전체 이동 시간과 추가 우회 시간을 바꾸어 읽지 않는다.
    @Test
    fun readingAndGleoRepliesShareBriefArrivalAndDetourTimes() = runBlocking {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        withContext(Dispatchers.Main.immediate) {
            for ((locale, minutes) in listOf(Locale.KOREA to "분", Locale.ENGLISH to "minutes")) {
                val context = instrumentation.targetContext.createConfigurationContext(
                    Configuration(instrumentation.targetContext.resources.configuration).apply {
                        setLocale(locale)
                    },
                )
                val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
                val spoken = mutableListOf<Pair<String, Boolean>>()
                val navigation = MutableStateFlow(
                    GildongiNavigationState(
                        navigation = NavigationState(
                            NavigationState.Phase.READY, NavigationState.Error.NONE,
                            null, -1, -1, "", "", "", true, true,
                        ),
                    ),
                )
                val speech = GildongiRecommendationSpeechController(
                    context,
                    scope,
                    navigation,
                    MutableStateFlow(
                        TripContextEngine.State(
                            TripSnapshot(TripJourney.from(JourneyEntryState())),
                        ),
                    ),
                    { MutableStateFlow(RecommendationOutput()) },
                    { true },
                    object : GildongiSpeechOutput {
                        override fun speakRecommendation(
                            text: String,
                            fromGleo: Boolean,
                            stillAllowed: () -> Boolean,
                        ) {
                            if (stillAllowed()) spoken += text to fromGleo
                        }

                        override fun stopSpeech() = Unit
                    },
                )
                try {
                    val place = VerifiedPlace(
                        RecommendationPlace(
                            "fixture",
                            "Cafe",
                            "fixture address",
                            PlacePoint(37.0, 127.0),
                            PlacePoint(37.0, 127.0),
                            "fixture",
                        ),
                        RoadEstimate(2_000, 300),
                        null,
                        PlaceRequest.CAFE,
                        matchesContext = true,
                    )
                    for ((detour, expectedMinutes) in listOf(
                        null to 5,
                        RoadEstimate(700, 180) to 3,
                        RoadEstimate(10, 0) to null,
                    )) {
                        spoken.clear()
                        val candidate = place.copy(detour = detour)
                        val entry = RecommendationCardEntry(
                            1,
                            GildongiJourneySession("fixture", 1, 1, null),
                            RecommendationCard.Place(candidate),
                            Long.MAX_VALUE,
                        )
                        speech.readRecommendation(entry)
                        speech.readVoiceReply(
                            RecommendationVoiceReply(RecommendationStatus.SELECTED, candidate) {
                                true
                            },
                        )
                        withTimeout(1_000L) {
                            while (spoken.size < 2) yield()
                        }
                        assertEquals(2, spoken.size)
                        assertEquals(listOf(false, true), spoken.map { it.second })
                        val text = spoken.first().first
                        assertEquals(text, spoken.last().first)
                        assertTrue(text.contains("Cafe"))
                        if (expectedMinutes != null) {
                            assertTrue(
                                text.contains("$expectedMinutes$minutes") ||
                                    text.contains("$expectedMinutes $minutes"),
                            )
                            assertFalse(text.contains(if (detour == null) "더" else "5$minutes"))
                        } else {
                            assertFalse(
                                "Zero added time must not become a one-second detour",
                                text.contains("1"),
                            )
                        }
                        assertFalse(text.contains("2000"))
                        assertFalse(text.contains("300"))
                        assertFalse(text.contains("180"))
                    }
                } finally {
                    speech.stop()
                    scope.cancel()
                }
            }
        }
    }
}
