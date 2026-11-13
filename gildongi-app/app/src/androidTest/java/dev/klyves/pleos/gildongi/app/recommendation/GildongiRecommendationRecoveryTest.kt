package dev.klyves.pleos.gildongi.app.recommendation

import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.klyves.pleos.gildongi.agent.commute.GildongiCommuteAgent
import dev.klyves.pleos.gildongi.agent.contract.GildongiAgentResult
import dev.klyves.pleos.gildongi.agent.contract.GildongiClock
import dev.klyves.pleos.gildongi.agent.contract.GildongiPlaceQuery
import dev.klyves.pleos.gildongi.agent.contract.GildongiRecommendationModelProvider
import dev.klyves.pleos.gildongi.agent.contract.GildongiRecommendationModelSession
import dev.klyves.pleos.gildongi.agent.contract.GildongiRequestSource
import dev.klyves.pleos.gildongi.agent.contract.GildongiRouteQuery
import dev.klyves.pleos.gildongi.agent.contract.PlacePoint
import dev.klyves.pleos.gildongi.agent.contract.PlaceRequest
import dev.klyves.pleos.gildongi.agent.contract.RecommendationPlace
import dev.klyves.pleos.gildongi.agent.contract.RecommendationPlaces
import dev.klyves.pleos.gildongi.agent.contract.RecommendationStatus
import dev.klyves.pleos.gildongi.agent.contract.RoadEstimate
import dev.klyves.pleos.gildongi.agent.routing.GildongiJourneyRouter
import dev.klyves.pleos.gildongi.agent.runtime.RecommendationEngine
import dev.klyves.pleos.gildongi.agent.travel.GildongiTravelAgent
import dev.klyves.pleos.gildongi.context.engine.TripContextEngine
import dev.klyves.pleos.gildongi.context.journey.JourneyContext
import dev.klyves.pleos.gildongi.context.journey.JourneyEntryPhase
import dev.klyves.pleos.gildongi.context.model.TripConflict
import dev.klyves.pleos.gildongi.context.model.TripFix
import dev.klyves.pleos.gildongi.context.model.TripJourney
import dev.klyves.pleos.gildongi.context.model.TripLocation
import dev.klyves.pleos.gildongi.context.model.TripMotion
import dev.klyves.pleos.gildongi.context.model.TripSignal
import dev.klyves.pleos.gildongi.context.model.TripSnapshot
import dev.klyves.pleos.gildongi.context.model.TripTime
import dev.klyves.pleos.gildongi.context.model.VehicleGpsComparison
import dev.klyves.pleos.gildongi.data.model.RecommendationModels
import dev.klyves.pleos.gildongi.input.command.RecommendationStart
import dev.klyves.pleos.gildongi.output.navigation.GildongiNavigationState
import dev.klyves.pleos.gildongi.output.navigation.GildongiRecommendationNavigation
import dev.klyves.pleos.gildongi.output.policy.VehiclePresentation
import dev.klyves.pleos.gildongi.output.recommendation.GildongiRecommendationOutputController
import dev.klyves.pleos.gildongi.output.recommendation.RecommendationCard
import dev.klyves.pleos.gildongi.output.recommendation.RecommendationMemory
import dev.klyves.pleos.kakaonavi.MapMarker
import dev.klyves.pleos.kakaonavi.NavigationDestination
import dev.klyves.pleos.kakaonavi.NavigationState
import dev.klyves.pleos.vehicle.SignalStatus
import java.net.SocketException
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.Interceptor
import okhttp3.MediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

// 범위: 실제 앱 연결 객체·Runner·Router·Agent·Engine·Models·OutputController를 테스트에서 조립한다.
// 생산 DI 팩토리(createGildongiRecommendations)는 구체 공급자를 직접 생성하므로 이 파일에서는 호출하지 않는다.
// 장소·경로·지도·차량/위치 입력은 고정 포트이고, 모델 HTTP는 기존 client 주입점의 interceptor로 제어한다.
// 실제 소켓·Android 기본망·LTE 재연결은 검증하지 않는다. 해당 실서비스 회귀와 구분하여 실행한다.
@RunWith(AndroidJUnit4::class)
class GildongiRecommendationRecoveryTest {
    // 검증: 카페의 Jev 요청 중 통신 오류가 나면 UNAVAILABLE로 끝나고, 복구만으로 요청을 재실행하지 않으며 새 명시 요청만 성공한다.
    @Test
    fun interruptedJevRequestDoesNotReplayAfterRecoveryButExplicitRequestSucceeds() = runBlocking {
        assertRecovery(PlaceRequest.CAFE, listOf(JEV_HOST, JEV_HOST))
    }

    // 검증: 짧은 휴식의 Claude 조회 선택 중 오류가 나면 장소 조회를 시작하지 않고, 복구 뒤 새 요청만 Claude→조회/경로→Jev를 실행한다.
    @Test
    fun interruptedClaudeLookupDoesNotReplayAfterRecoveryButExplicitRequestSucceeds() =
        runBlocking {
            assertRecovery(PlaceRequest.SHORT_BREAK, listOf(CLAUDE_HOST, CLAUDE_HOST, JEV_HOST))
        }

    // 검증: HTTP 503 공급자 오류는 UNAVAILABLE, 정상 HTTP 200의 명시적 defer 선택은 DEFERRED로 구분하며 둘 다 카드·안내를 만들지 않는다.
    @Test
    fun providerHttpErrorAndSuccessfulModelDeferralRemainDifferentOutcomes() = runBlocking {
        for ((reply, expected) in listOf(
            ProviderReply.HTTP_ERROR to RecommendationStatus.UNAVAILABLE,
            ProviderReply.DEFER to RecommendationStatus.DEFERRED,
        )) {
            val fixture =
                withContext(Dispatchers.Main) { Fixture(interruptFirst = false, reply = reply) }
            try {
                withContext(Dispatchers.Main) {
                    assertEquals(RecommendationStart.STARTED, fixture.start(PlaceRequest.CAFE))
                }
                withTimeout(5_000) { fixture.recommendations.state.first { it.status == expected } }
                withContext(Dispatchers.Main) {
                    assertEquals(expected, fixture.completed.single().result.status)
                    assertEquals(listOf(1L), fixture.completed.map { it.input.requestId })
                    assertEquals(listOf(JEV_HOST), fixture.transport.hosts.toList())
                    assertEquals(
                        listOf(
                            if (reply ==
                                ProviderReply.HTTP_ERROR
                            ) {
                                503
                            } else {
                                200
                            },
                        ),
                        fixture.transport.httpStatuses.toList(),
                    )
                    assertEquals(0, fixture.transport.ioFailures.get())
                    assertFalse(fixture.runner.isRunning)
                    assertNull(fixture.recommendations.state.value.current)
                    assertTrue(fixture.navigation.markers.isEmpty())
                    assertEquals(0, fixture.navigation.starts)
                }
            } finally {
                withContext(Dispatchers.Main) { fixture.close() }
            }
        }
    }

    private suspend fun assertRecovery(kind: PlaceRequest, expectedHosts: List<String>) {
        val fixture = withContext(Dispatchers.Main) { Fixture() }
        try {
            withContext(Dispatchers.Main) {
                assertEquals(RecommendationStart.STARTED, fixture.start(kind))
            }
            // HTTP 요청이 실제 어댑터에서 enqueue되어 interceptor에 진입한 뒤에만 연결 실패를 발생시킨다.
            withTimeout(5_000) { fixture.transport.firstRequestStarted.await() }
            withContext(Dispatchers.Main) {
                assertEquals(
                    RecommendationStatus.SEARCHING,
                    fixture.recommendations.state.value.status,
                )
                assertTrue(fixture.runner.isRunning)
                assertEquals(1L, fixture.memory.sequence)
                assertEquals(listOf(expectedHosts.first()), fixture.transport.hosts.toList())
                assertEquals(if (kind == PlaceRequest.CAFE) 1 else 0, fixture.placeLookups)
                assertEquals(if (kind == PlaceRequest.CAFE) 1 else 0, fixture.routeLookups)
            }
            fixture.transport.disconnectInFlight()
            withTimeout(5_000) {
                fixture.recommendations.state.first {
                    it.status == RecommendationStatus.UNAVAILABLE
                }
            }
            val stateCount = withContext(Dispatchers.Main) {
                assertEquals(1, fixture.transport.ioFailures.get())
                assertTrue(fixture.transport.httpStatuses.isEmpty())
                assertFalse(fixture.runner.isRunning)
                assertEquals(listOf(1L), fixture.completed.map { it.input.requestId })
                assertNull(fixture.recommendations.state.value.current)
                assertTrue(fixture.navigation.markers.isEmpty())
                fixture.outputStatuses.size
            }
            fixture.transport.reconnect()
            // 복구 후 실제 4초 동안 앞화면의 반복 관측도 전달한다. 단순 상태 복사로 재검색을 흉내 내지 않는다.
            repeat(8) {
                delay(500)
                withContext(Dispatchers.Main) {
                    fixture.refreshObservations()
                    assertEquals(
                        RecommendationStatus.UNAVAILABLE,
                        fixture.recommendations.state.value.status,
                    )
                    assertEquals(listOf(expectedHosts.first()), fixture.transport.hosts.toList())
                    assertEquals(1, fixture.modelLoads)
                    assertEquals(1L, fixture.memory.sequence)
                    assertEquals(listOf(1L), fixture.completed.map { it.input.requestId })
                    assertFalse(fixture.runner.isRunning)
                    assertNull(fixture.recommendations.state.value.current)
                    assertTrue(fixture.navigation.markers.isEmpty())
                    assertEquals(0, fixture.navigation.starts)
                }
            }
            withContext(Dispatchers.Main) {
                assertTrue(
                    fixture.outputStatuses.drop(stateCount).all {
                        it ==
                            RecommendationStatus.UNAVAILABLE
                    },
                )
                assertEquals(RecommendationStart.STARTED, fixture.start(kind))
                assertEquals(2L, fixture.memory.sequence)
            }
            withTimeout(5_000) {
                fixture.recommendations.state.first { it.status == RecommendationStatus.SELECTED }
            }
            withContext(Dispatchers.Main) {
                val card = requireNotNull(fixture.recommendations.state.value.current)
                assertEquals(2L, card.id)
                assertEquals(fixture.place, (card.card as RecommendationCard.Place).place.place)
                assertEquals(listOf(1L, 2L), fixture.completed.map { it.input.requestId })
                assertEquals(
                    listOf(RecommendationStatus.UNAVAILABLE, RecommendationStatus.SELECTED),
                    fixture.completed.map {
                        it.result.status
                    },
                )
                assertEquals(expectedHosts, fixture.transport.hosts.toList())
                assertEquals(2, fixture.modelLoads)
                assertEquals(if (kind == PlaceRequest.CAFE) 2 else 1, fixture.placeLookups)
                assertEquals(if (kind == PlaceRequest.CAFE) 2 else 1, fixture.routeLookups)
                assertEquals(
                    listOf(requireNotNull(fixture.place.providerId)),
                    fixture.navigation.markers.map {
                        it.id
                    },
                )
                assertEquals(0, fixture.navigation.starts)
                assertEquals(0, fixture.speechRequests)
                assertFalse(fixture.runner.isRunning)
            }
        } finally {
            withContext(Dispatchers.Main) { fixture.close() }
        }
    }

    private enum class ProviderReply { SELECT, DEFER, HTTP_ERROR }

    private class Fixture(
        interruptFirst: Boolean = true,
        reply: ProviderReply = ProviderReply.SELECT,
    ) {
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        private var now = TripTime(10_000, 10_000)
        private val origin = PlacePoint(35.989, 126.711)
        val place = RecommendationPlace(
            "fixture:cafe",
            "시험용 카페",
            "시험용 주소",
            PlacePoint(35.990, 126.712),
            PlacePoint(35.990, 126.712),
            "fixture:cafe",
        )
        private var trip = TripSnapshot(
            TripJourney(JourneyEntryPhase.ACTIVE, "fixture", JourneyContext("여행 중", 1), 1, null),
            session = 1,
            collecting = true,
            location = location(),
            quality = mapOf(
                TripSignal.LOCATION to SignalStatus.AVAILABLE,
                TripSignal.UX_RESTRICTIONS to SignalStatus.AVAILABLE,
            ),
            motion = TripMotion.PARKED,
            vehicleGps = VehicleGpsComparison(TripConflict.CLEAR),
        )
        val navigation = Navigation()
        val memory = RecommendationMemory()
        val transport = ModelTransport(interruptFirst, reply)
        private val client = OkHttpClient.Builder()
            .callTimeout(4, TimeUnit.SECONDS)
            .retryOnConnectionFailure(false)
            .followRedirects(false)
            .followSslRedirects(false)
            .addInterceptor(transport)
            .build()
        private val models =
            RecommendationModels(
                "fixture-key",
                "fixture-jev",
                "fixture-key",
                "fixture-claude",
                client,
            )
        var modelLoads = 0
        var placeLookups = 0
        var routeLookups = 0
        var speechRequests = 0
        val completed = mutableListOf<GildongiAgentResult>()
        val outputStatuses = mutableListOf<RecommendationStatus>()
        val runner: GildongiRecommendationRunner
        private val output: GildongiRecommendationOutputController
        val recommendations: GildongiRecommendations

        init {
            val places = object : RecommendationPlaces {
                override suspend fun search(query: GildongiPlaceQuery): List<RecommendationPlace> {
                    placeLookups++
                    assertEquals(PlaceRequest.CAFE, query.kind)
                    assertEquals(origin, query.center)
                    return listOf(place)
                }
                override suspend fun route(query: GildongiRouteQuery): RoadEstimate {
                    routeLookups++
                    assertEquals(origin, query.origin)
                    assertEquals(place.approach, query.destination)
                    assertNull(query.via)
                    return RoadEstimate(500, 60)
                }
            }
            val provider = object : GildongiRecommendationModelProvider {
                override suspend fun load(): GildongiRecommendationModelSession {
                    modelLoads++
                    return models
                }
            }
            val clock = object : GildongiClock {
                override fun now() = this@Fixture.now
            }
            val engine = RecommendationEngine(places, provider) { now.elapsedMillis }
            val router =
                GildongiJourneyRouter(
                    listOf(GildongiTravelAgent(engine), GildongiCommuteAgent(engine)),
                )
            lateinit var running: GildongiRecommendationRunner
            lateinit var outgoing: GildongiRecommendationOutputController
            outgoing = GildongiRecommendationOutputController(
                scope, memory, { trip }, { trip.motion == TripMotion.PARKED }, navigation, { true },
                { speechRequests++ }, { speechRequests++ },
                { outputStatuses += outgoing.state.value.status },
                { running.isRunning }, { running.isCurrent(it.input, it.prepared) }, clock,
            )
            running = GildongiRecommendationRunner(
                scope,
                { TripContextEngine.State(trip) },
                {
                    val map = navigation.state.value.navigation
                    GildongiRecommendationReadiness(
                        trip.motion == TripMotion.PARKED,
                        map.phase in
                            setOf(NavigationState.Phase.READY, NavigationState.Phase.GUIDING),
                        map.mapReady,
                    )
                },
                clock,
                memory::nextId,
                router,
                outgoing::showStatus,
                { result ->
                    completed += result
                    outgoing.accept(result)
                },
            )
            runner = running
            output = outgoing
            recommendations = GildongiRecommendations(runner, output)
            recommendations.onPresentation(VehiclePresentation.PARKED)
        }

        fun start(kind: PlaceRequest) =
            recommendations.startSearch(kind, 1, GildongiRequestSource.SCREEN)

        fun refreshObservations() {
            now = TripTime(now.elapsedMillis + 500, now.utcMillis + 500)
            trip = trip.copy(revision = trip.revision + 1, location = location())
            recommendations.onTripUpdated(trip)
            recommendations.onPresentation(VehiclePresentation.PARKED)
        }

        private fun location() = TripLocation(
            SignalStatus.AVAILABLE,
            TripFix(
                origin.latitude,
                origin.longitude,
                0.0,
                0f,
                1f,
                now.utcMillis,
                now.elapsedMillis,
            ),
        )

        fun close() {
            transport.release.countDown()
            recommendations.clear()
            scope.cancel()
            client.dispatcher().cancelAll()
            client.connectionPool().evictAll()
            client.dispatcher().executorService().shutdown()
        }
    }

    // 실제 Models의 enqueue/onFailure/onResponse를 통과하되 외부 서버에 요청하지 않는 제어 가능한 전송 경계다.
    private class ModelTransport(interruptFirst: Boolean, private val reply: ProviderReply) :
        Interceptor {
        private val first = AtomicBoolean(interruptFirst)

        @Volatile private var connected = true
        val firstRequestStarted = CompletableDeferred<Unit>()
        val release = CountDownLatch(1)
        val hosts = CopyOnWriteArrayList<String>()
        val httpStatuses = CopyOnWriteArrayList<Int>()
        val ioFailures = AtomicInteger()

        fun disconnectInFlight() {
            connected = false
            release.countDown()
        }
        fun reconnect() {
            connected = true
        }

        override fun intercept(chain: Interceptor.Chain): Response {
            val request = chain.request()
            val host = request.url().host()
            hosts += host
            if (first.compareAndSet(true, false)) {
                firstRequestStarted.complete(Unit)
                if (!release.await(
                        5,
                        TimeUnit.SECONDS,
                    )
                ) {
                    throw SocketException("Fixture did not release the in-flight request")
                }
            }
            if (!connected) {
                ioFailures.incrementAndGet()
                throw SocketException("Fixture connection lost after the model request started")
            }
            val status = if (reply == ProviderReply.HTTP_ERROR) 503 else 200
            httpStatuses += status
            val body = when {
                status == 503 -> """{"error":"fixture_unavailable"}"""
                host == CLAUDE_HOST -> """
                    {"stop_reason":"tool_use","content":[
                      {"type":"tool_use","name":"find_nearby_places","input":{"kind":"CAFE"}}
                    ]}
                """.trimIndent()
                host == JEV_HOST -> {
                    val choice = if (reply == ProviderReply.DEFER) "defer" else "p0"
                    """{"model":"fixture-jev","answers":{"selection":{"type":"choice","choice":"$choice","confidence":0.95}}}"""
                }
                else -> throw SocketException("Unexpected model host in fixture: $host")
            }
            return Response.Builder().request(request).protocol(Protocol.HTTP_1_1)
                .code(status).message(if (status == 503) "Service Unavailable" else "OK")
                .body(ResponseBody.create(MediaType.get("application/json"), body)).build()
        }
    }

    // 지도는 준비 상태와 출력된 핀/안내 호출만 기록한다. 이 테스트가 실제 길안내를 시작하지 않도록 SDK를 연결하지 않는다.
    private class Navigation : GildongiRecommendationNavigation {
        override val state = MutableStateFlow(
            GildongiNavigationState(
                journeyGeneration = 1,
                navigation = NavigationState(
                    NavigationState.Phase.READY, NavigationState.Error.NONE, null,
                    -1, -1, "", "", "", true, true,
                ),
            ),
        )
        var markers = emptyList<MapMarker>()
        var starts = 0
        override fun canNavigate() = true
        override fun showMarker(id: String) = Unit
        override fun setMarkers(markers: List<MapMarker>, selectedId: String?) {
            this.markers = markers
        }
        override fun setMarkerListener(listener: (String, Int) -> Unit) = Unit
        override fun navigate(
            destination: NavigationDestination,
            generation: Long,
            stillAllowed: () -> Boolean,
        ) {
            starts++
        }
    }

    private companion object {
        const val JEV_HOST = "api.typesafe.ai"
        const val CLAUDE_HOST = "api.anthropic.com"
    }
}
