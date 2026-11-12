package dev.klyves.pleos.gildongi.agent.runtime

import dev.klyves.pleos.gildongi.agent.commute.GildongiCommuteAgent
import dev.klyves.pleos.gildongi.agent.contract.GildongiAgentExecutor
import dev.klyves.pleos.gildongi.agent.contract.GildongiAgentInput
import dev.klyves.pleos.gildongi.agent.contract.GildongiAgentResult
import dev.klyves.pleos.gildongi.agent.contract.GildongiClock
import dev.klyves.pleos.gildongi.agent.contract.GildongiPreparedRecommendation
import dev.klyves.pleos.gildongi.agent.contract.GildongiRecommendationAgent
import dev.klyves.pleos.gildongi.agent.contract.GildongiRequestSource
import dev.klyves.pleos.gildongi.agent.contract.PlacePoint
import dev.klyves.pleos.gildongi.agent.contract.PlaceRequest
import dev.klyves.pleos.gildongi.agent.contract.RecommendationResult
import dev.klyves.pleos.gildongi.agent.contract.RecommendationStatus
import dev.klyves.pleos.gildongi.agent.routing.GildongiJourneyRouter
import dev.klyves.pleos.gildongi.agent.travel.GildongiTravelAgent
import dev.klyves.pleos.gildongi.app.recommendation.GildongiRecommendationReadiness
import dev.klyves.pleos.gildongi.app.recommendation.GildongiRecommendationRunner
import dev.klyves.pleos.gildongi.context.engine.TripContextEngine
import dev.klyves.pleos.gildongi.context.journey.JourneyContext
import dev.klyves.pleos.gildongi.context.journey.JourneyEntryPhase
import dev.klyves.pleos.gildongi.context.model.TripDestination
import dev.klyves.pleos.gildongi.context.model.TripFix
import dev.klyves.pleos.gildongi.context.model.TripJourney
import dev.klyves.pleos.gildongi.context.model.TripLocation
import dev.klyves.pleos.gildongi.context.model.TripMotion
import dev.klyves.pleos.gildongi.context.model.TripNavigation
import dev.klyves.pleos.gildongi.context.model.TripRouteProgress
import dev.klyves.pleos.gildongi.context.model.TripSignal
import dev.klyves.pleos.gildongi.context.model.TripSnapshot
import dev.klyves.pleos.gildongi.context.model.TripTime
import dev.klyves.pleos.gildongi.input.command.RecommendationStart
import dev.klyves.pleos.vehicle.SignalStatus
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GildongiRecommendationRunnerTest {
    @Test
    fun oneFlightSharesTheContextAndCancelsWhenLocationEvidenceIsLost() {
        val fixture = Fixture()
        try {
            assertEquals(RecommendationStart.STARTED, fixture.start())
            assertEquals(RecommendationStart.BUSY, fixture.start())
            assertEquals(1, fixture.sequence)
            assertEquals(fixture.context.snapshot, fixture.received?.snapshot)
            fixture.context =
                fixture.context.copy(snapshot = fixture.context.snapshot.copy(quality = emptyMap()))
            fixture.runner.onTripUpdated()
            assertFalse(fixture.runner.isRunning)
            assertTrue(fixture.cancelled)
            fixture.gate.complete(RecommendationResult(RecommendationStatus.DEFERRED))
            assertTrue(fixture.results.isEmpty())
        } finally {
            fixture.close()
        }
    }

    @Test
    fun aLateResultCannotCrossACollectionSessionEvenWithoutAnUpdateCallback() {
        val fixture = Fixture()
        try {
            fixture.start()
            fixture.context =
                fixture.context.copy(snapshot = fixture.context.snapshot.copy(session = 2))
            fixture.gate.complete(RecommendationResult(RecommendationStatus.DEFERRED))
            assertTrue(fixture.results.isEmpty())
            assertEquals(RecommendationStatus.IDLE, fixture.statuses.last())
        } finally {
            fixture.close()
        }
    }

    @Test
    fun brieflyLeavingParkDoesNotReplayAGleoReplyAfterParkingAgain() {
        val fixture = Fixture()
        try {
            fixture.start(GildongiRequestSource.GLEO)
            fixture.parked = false
            fixture.context =
                fixture.context.copy(
                    snapshot = fixture.context.snapshot.copy(motion = TripMotion.MOVING),
                )
            fixture.runner.onTripUpdated()
            fixture.parked = true
            fixture.context =
                fixture.context.copy(
                    snapshot = fixture.context.snapshot.copy(motion = TripMotion.PARKED),
                )
            fixture.runner.onTripUpdated()
            fixture.gate.complete(RecommendationResult(RecommendationStatus.DEFERRED))
            assertFalse(fixture.results.single().voiceAllowed)
            assertEquals(GildongiRequestSource.GLEO, fixture.results.single().input.source)
        } finally {
            fixture.close()
        }
    }

    @Test
    fun agentRegistrationDoesNotRequireChangingTheRunnerAndForeignResultsAreRejected() {
        val fixture = Fixture(foreignResult = true)
        try {
            fixture.start()
            fixture.gate.complete(RecommendationResult(RecommendationStatus.DEFERRED))
            assertTrue(fixture.results.isEmpty())
            assertEquals(RecommendationStatus.IDLE, fixture.statuses.last())
        } finally {
            fixture.close()
        }
    }

    @Test
    fun commuteNeedsAConfirmedRouteAndUsesItsDestination() {
        val fixture = Fixture()
        try {
            val current = fixture.context.snapshot
            fixture.context = fixture.context.copy(
                snapshot = current.copy(
                    journey = current.journey.copy(context = JourneyContext("안양으로 출근 중", 1)),
                ),
            )
            assertEquals(RecommendationStart.NEEDS_ROUTE, fixture.start())
            assertEquals(0, fixture.sequence)
            fixture.context = fixture.context.copy(
                snapshot = fixture.context.snapshot.copy(
                    navigation = TripNavigation(
                        routeRevision = 9,
                        guiding = true,
                        destination = TripDestination("confirmed", 37.1, 127.1),
                        progress = TripRouteProgress(9, 1_000, 300, 10_000, 10_000),
                    ),
                    quality =
                    current.quality + (TripSignal.ROUTE_PROGRESS to SignalStatus.AVAILABLE),
                ),
            )
            assertEquals(RecommendationStart.STARTED, fixture.start())
            fixture.gate.complete(RecommendationResult(RecommendationStatus.DEFERRED))
            assertEquals("commute", fixture.results.single().agentId)
            assertEquals(PlacePoint(37.1, 127.1), fixture.results.single().prepared.destination)
        } finally {
            fixture.close()
        }
    }

    private class Fixture(foreignResult: Boolean = false) {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val gate = CompletableDeferred<RecommendationResult>()
        var sequence = 0L
        var parked = true
        var cancelled = false
        var received: GildongiAgentInput? = null
        val statuses = mutableListOf<RecommendationStatus>()
        val results = mutableListOf<GildongiAgentResult>()
        var context = TripContextEngine.State(
            TripSnapshot(
                TripJourney(
                    JourneyEntryPhase.ACTIVE,
                    "journey",
                    JourneyContext("여행 중", 1),
                    1,
                    null,
                ),
                session = 1,
                collecting = true,
                location = TripLocation(
                    SignalStatus.AVAILABLE,
                    TripFix(37.0, 127.0, 0.0, 0f, 1f, 10_000, 10_000),
                ),
                quality = mapOf(
                    TripSignal.LOCATION to SignalStatus.AVAILABLE,
                    TripSignal.UX_RESTRICTIONS to SignalStatus.AVAILABLE,
                ),
                motion = TripMotion.PARKED,
            ),
        )
        val executor = object : GildongiAgentExecutor {
            override suspend fun execute(
                input: GildongiAgentInput,
                prepared: GildongiPreparedRecommendation,
            ): RecommendationResult {
                received = input
                return try {
                    gate.await()
                } finally {
                    cancelled = !gate.isCompleted
                }
            }
        }
        private val travel = GildongiTravelAgent(executor)
        private val registered = object : GildongiRecommendationAgent by travel {
            override val id = "registered-fixture"
            override fun priority(input: GildongiAgentInput) = 200
            override suspend fun recommend(
                input: GildongiAgentInput,
                prepared: GildongiPreparedRecommendation,
            ): GildongiAgentResult {
                val result = executor.execute(input, prepared)
                return GildongiAgentResult(
                    input.copy(requestId = input.requestId + 1),
                    id,
                    prepared,
                    result,
                )
            }
        }
        val runner = GildongiRecommendationRunner(
            scope,
            { context },
            { GildongiRecommendationReadiness(parked, true, true) },
            object : GildongiClock {
                override fun now() = TripTime(10_000, 10_000)
            },
            {
                ++sequence
            },
            GildongiJourneyRouter(
                if (foreignResult) {
                    listOf(
                        travel,
                        registered,
                    )
                } else {
                    listOf(travel, GildongiCommuteAgent(executor))
                },
            ),
            statuses::add,
            results::add,
        )
        fun start(source: GildongiRequestSource = GildongiRequestSource.SCREEN) =
            runner.start(PlaceRequest.CONTEXTUAL, 1, source)
        fun close() = scope.cancel()
    }
}
