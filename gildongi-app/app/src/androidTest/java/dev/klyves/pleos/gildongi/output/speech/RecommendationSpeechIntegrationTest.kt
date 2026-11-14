package dev.klyves.pleos.gildongi.output.speech

import android.content.res.Configuration
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.klyves.pleos.gildongi.agent.contract.GildongiJourneySession
import dev.klyves.pleos.gildongi.agent.contract.GildongiVehicleAdvice
import dev.klyves.pleos.gildongi.agent.contract.GildongiVehicleAgentInput
import dev.klyves.pleos.gildongi.agent.contract.GildongiVehicleAgentResult
import dev.klyves.pleos.gildongi.agent.contract.PlacePoint
import dev.klyves.pleos.gildongi.agent.contract.PlaceRequest
import dev.klyves.pleos.gildongi.agent.contract.RecommendationPlace
import dev.klyves.pleos.gildongi.agent.contract.RecommendationStatus
import dev.klyves.pleos.gildongi.agent.contract.RoadEstimate
import dev.klyves.pleos.gildongi.agent.contract.VehicleAdviceKind
import dev.klyves.pleos.gildongi.agent.contract.VerifiedPlace
import dev.klyves.pleos.gildongi.app.runtime.GildongiServices
import dev.klyves.pleos.gildongi.context.engine.TripContextEngine
import dev.klyves.pleos.gildongi.context.journey.JourneyEntryState
import dev.klyves.pleos.gildongi.context.model.TripJourney
import dev.klyves.pleos.gildongi.context.model.TripSnapshot
import dev.klyves.pleos.gildongi.context.model.TripTime
import dev.klyves.pleos.gildongi.output.navigation.GildongiNavigationState
import dev.klyves.pleos.gildongi.output.presentation.speech
import dev.klyves.pleos.gildongi.output.recommendation.RecommendationCard
import dev.klyves.pleos.gildongi.output.recommendation.RecommendationCardEntry
import dev.klyves.pleos.gildongi.output.recommendation.RecommendationOutput
import dev.klyves.pleos.gildongi.output.recommendation.VehicleAdviceOutput
import dev.klyves.pleos.gildongi.output.recommendation.VehicleAdvicePhase
import dev.klyves.pleos.kakaonavi.NavigationAudioFixture
import dev.klyves.pleos.kakaonavi.NavigationState
import dev.klyves.pleos.tts.PlaybackPhase
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

// Android 리소스·SpeechController와 내비 고정 신호를 사용한다. 기본은 TTS 기록 대체이며
// 명시적 서비스 항목만 실제 차량·TTS를 연결한다. 실제 지도 음성·물리 스피커 청취 시험은 아니다.
@RunWith(AndroidJUnit4::class)
class RecommendationSpeechIntegrationTest {
    @Test
    fun automaticRepliesWaitForSpeechAndNavigationAndDropStaleCards() = runBlocking {
        withContext(Dispatchers.Main.immediate) {
            for (invalidate in listOf(false, true)) {
                val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
                val navigation = MutableStateFlow(
                    GildongiNavigationState(
                        navigation = NavigationAudioFixture.state(
                            NavigationState.Phase.GUIDING,
                            false,
                        ),
                    ),
                )
                var busy = true
                var current = true
                val spoken = mutableListOf<Boolean>()
                val speech = GildongiRecommendationSpeechController(
                    InstrumentationRegistry.getInstrumentation().targetContext,
                    scope,
                    navigation,
                    MutableStateFlow(
                        TripContextEngine.State(
                            TripSnapshot(TripJourney.from(JourneyEntryState())),
                        ),
                    ),
                    { MutableStateFlow(RecommendationOutput()) },
                    { current },
                    object : GildongiSpeechOutput {
                        override val isSpeechBusy: Boolean get() = busy
                        override fun speakRecommendation(
                            text: String,
                            fromGleo: Boolean,
                            stillAllowed: () -> Boolean,
                        ) {
                            assertTrue(stillAllowed())
                            spoken += fromGleo
                        }
                        override fun stopSpeech() = Unit
                    },
                )
                val point = PlacePoint(37.0, 127.0)
                val place = VerifiedPlace(
                    RecommendationPlace("fixture", "Cafe", "", point, point, "fixture"),
                    RoadEstimate(500, 60),
                    null,
                    PlaceRequest.CAFE,
                )
                try {
                    speech.readVoiceReply(
                        RecommendationVoiceReply(
                            RecommendationStatus.SELECTED,
                            place,
                            automatic = true,
                        ) { current },
                    )
                    delay(150)
                    assertTrue(speech.hasPendingReply)
                    assertTrue(spoken.isEmpty())
                    navigation.value = navigation.value.copy(
                        navigation = NavigationAudioFixture.state(
                            NavigationState.Phase.GUIDING,
                            true,
                        ),
                    )
                    busy = false
                    delay(150)
                    assertTrue(spoken.isEmpty())
                    current = !invalidate
                    navigation.value = navigation.value.copy(
                        navigation = NavigationAudioFixture.state(
                            NavigationState.Phase.GUIDING,
                            false,
                        ),
                    )
                    withTimeout(1_000) { while (speech.hasPendingReply) delay(20) }
                    assertEquals(if (invalidate) emptyList<Boolean>() else listOf(false), spoken)
                } finally {
                    speech.stop()
                    scope.cancel()
                }
            }
        }
    }

    // 내비 재생 신호는 고정 입력, 차량 수신·오디오 포커스·TTS 중지는 실제 서비스로 확인한다.
    // 호스트에서 P/0 또는 D 입력과 차량 권한을 준비하고 -e verifyVehiclePlayback true로 실행한다.
    @Test
    fun navigationAudioStopsActualVehicleSpeechAndTheSameAdviceDoesNotReplay() = runBlocking {
        assumeTrue(
            "Requires real vehicle and TTS services",
            InstrumentationRegistry.getArguments().getString("verifyVehiclePlayback") == "true",
        )
        withContext(Dispatchers.Main.immediate) {
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
            val services = GildongiServices(context, {}, {})
            val navigation = MutableStateFlow(GildongiNavigationState())
            val snapshot = TripSnapshot(TripJourney.from(JourneyEntryState()))
            val policy = GildongiRecommendationSpeechController(
                context,
                scope,
                navigation,
                MutableStateFlow(TripContextEngine.State(snapshot)),
                { MutableStateFlow(RecommendationOutput()) },
                { true },
                services,
            )
            var clock = 0L
            val output = VehicleAdviceOutput(
                VehicleAdvicePhase.READY,
                GildongiVehicleAgentResult(
                    GildongiVehicleAgentInput(
                        GildongiJourneySession("playback-fixture", 1, 1, null),
                        snapshot,
                        TripTime(0, 0),
                    ),
                    listOf(GildongiVehicleAdvice(VehicleAdviceKind.GROUP_BREAK, emptySet())),
                    emptySet(),
                ),
            )
            val controller = GildongiVehicleSpeechController(
                GildongiVehicleSpeechMemory(),
                { clock },
            ) { advice, current ->
                services.speakAutomaticVehicleAdvice(
                    context.getString(requireNotNull(advice.proposal).kind.speech),
                    current,
                )
            }
            fun updateNavigation(playing: Boolean?) {
                navigation.value = navigation.value.copy(
                    navigation = NavigationAudioFixture.state(
                        NavigationState.Phase.GUIDING,
                        playing,
                    ),
                )
                services.checkRecommendationSpeech()
                controller.update(output, !services.state.value.playback.isBusy) {
                    services.canAnnounceVehicleAdvice() && policy.canAnnounceVehicleAdvice()
                }
            }
            try {
                services.start()
                withTimeout(15_000L) {
                    while (!services.canAnnounceVehicleAdvice()) delay(100)
                }
                updateNavigation(true)
                clock += 2_000
                updateNavigation(true)
                assertFalse(services.state.value.playback.isBusy)
                updateNavigation(null)
                assertFalse(services.state.value.playback.isBusy)
                updateNavigation(false)
                clock += 1_500
                updateNavigation(false)
                withTimeout(20_000L) {
                    while (services.state.value.playback.phase != PlaybackPhase.PLAYING) delay(50)
                }
                updateNavigation(true)
                assertEquals(PlaybackPhase.STOPPED, services.state.value.playback.phase)
                clock += 2_000
                updateNavigation(false)
                clock += 2_000
                updateNavigation(false)
                assertEquals(PlaybackPhase.STOPPED, services.state.value.playback.phase)
            } finally {
                services.close()
                scope.cancel()
            }
        }
    }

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
                Triple(NavigationState.Phase.READY, true, false),
                Triple(NavigationState.Phase.ROUTING, false, false),
                Triple(NavigationState.Phase.GUIDING, true, false),
                Triple(NavigationState.Phase.GUIDING, null, false),
                Triple(NavigationState.Phase.GUIDING, false, true),
                Triple(NavigationState.Phase.ERROR, false, true),
                Triple(NavigationState.Phase.ERROR, true, false),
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
