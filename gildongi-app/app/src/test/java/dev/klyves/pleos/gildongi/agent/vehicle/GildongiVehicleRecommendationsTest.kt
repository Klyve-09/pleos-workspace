package dev.klyves.pleos.gildongi.agent.vehicle

import dev.klyves.pleos.gildongi.agent.contract.PlaceRequest
import dev.klyves.pleos.gildongi.app.recommendation.GildongiVehicleRecommendations
import dev.klyves.pleos.gildongi.context.journey.JourneyContext
import dev.klyves.pleos.gildongi.context.journey.JourneyEntryPhase
import dev.klyves.pleos.gildongi.context.model.TripJourney
import dev.klyves.pleos.gildongi.context.model.TripSnapshot
import dev.klyves.pleos.gildongi.context.model.TripTime
import dev.klyves.pleos.gildongi.output.recommendation.VehicleAdvicePhase
import dev.klyves.pleos.vehicle.SignalStatus
import dev.klyves.pleos.vehicle.VehicleAdviceSnapshot
import dev.klyves.pleos.vehicle.VehicleSignal
import dev.klyves.pleos.vehicle.VehicleSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

// 범위: 실제 차량 추천 실행 객체에 직접 만든 여정·신호와 정차/음성 허용 함수를 주입한다. SDK·장소 Runner·음성 재생은 호출 기록으로 대체한다.
class GildongiVehicleRecommendationsTest {
    // 검증: 상태 갱신만으로 추천하지 않고 명시 요청 후에도 장소를 조회하지 않다가 findPlace에서 카페 조회를 한 번 전달한다.
    @Test
    fun observationsNeverStartARecommendationOrLookup() {
        val f = Fixture()
        f.owner.onTripUpdated()
        assertEquals(VehicleAdvicePhase.IDLE, f.owner.state.value.phase)
        assertTrue(f.lookups.isEmpty())
        f.owner.request()
        assertEquals(VehicleAdvicePhase.READY, f.owner.state.value.phase)
        assertTrue(f.lookups.isEmpty())
        f.owner.findPlace()
        assertEquals(listOf(PlaceRequest.CAFE), f.lookups)
    }

    // 검증: 정차 허용값을 false로 바꾸었다 복구하면 기존 결과는 CHANGED로 남고 낭독·장소 조회를 다시 실행하지 않는다.
    @Test
    fun leavingParkInvalidatesTheActionAndDoesNotReplayItOnReturn() {
        val f = Fixture()
        f.owner.request()
        f.parked = false
        f.owner.onTripUpdated()
        f.parked = true
        f.owner.onTripUpdated()
        f.owner.read()
        f.owner.findPlace()
        assertEquals(VehicleAdvicePhase.CHANGED, f.owner.state.value.phase)
        assertTrue(f.lookups.isEmpty())
        assertEquals(0, f.reads)
    }

    // 검증: 결과의 차량 근거를 제거하면 갱신 콜백 이전의 장소 조회도 거절하고 이후 상태를 CHANGED로 바꾼다.
    @Test
    fun changedEvidenceBlocksAnOldActionEvenBeforeTheUpdateCallback() {
        val f = Fixture()
        f.owner.request()
        f.trip = f.trip.copy(vehicle = VehicleSnapshot())
        f.owner.findPlace()
        assertTrue(f.lookups.isEmpty())
        f.owner.onTripUpdated()
        assertEquals(VehicleAdvicePhase.CHANGED, f.owner.state.value.phase)
    }

    // 검증: 수집 세션·여정 ID·갱신 번호·경로 번호 변경 각각에 대해 기존 결과의 낭독과 장소 조회를 거절한다.
    @Test
    fun journeyCollectionAndRouteAreCheckedAgainForSpeechAndLookup() {
        for (change in listOf<(Fixture) -> Unit>(
            { it.trip = it.trip.copy(session = 2) },
            { it.trip = it.trip.copy(journey = it.trip.journey.copy(id = "new-journey")) },
            { it.trip = it.trip.copy(journey = it.trip.journey.copy(revision = 2)) },
            { it.trip = it.trip.copy(navigation = it.trip.navigation.copy(routeRevision = 2)) },
        )) {
            val f = Fixture()
            f.owner.request()
            assertEquals(VehicleAdvicePhase.READY, f.owner.state.value.phase)
            change(f)
            f.owner.read()
            f.owner.findPlace()
            assertEquals(0, f.reads)
            assertTrue(f.lookups.isEmpty())
        }
    }

    // 검증: 차량 근거를 계속 갱신해도 결과는 최초 요청부터 30초까지 유효하고 30,001ms부터 낭독·장소 조회를 막는다.
    // 범위: 동일한 유효 근거를 유지하여 25초 신호 만료가 결과 수명 검사를 대신 통과시키지 못하게 한다.
    @Test
    fun resultExpiresAfterThirtySecondsEvenWithFreshEvidence() {
        for (age in listOf(29_999L, 30_000L, 30_001L)) {
            val f = Fixture()
            f.owner.request()
            val original = requireNotNull(f.owner.state.value.result)
            repeat(2) {
                f.advance(10_000, refreshEvidence = true)
                f.owner.onTripUpdated()
                assertEquals(VehicleAdvicePhase.READY, f.owner.state.value.phase)
                assertEquals(original, f.owner.state.value.result)
            }
            f.advance(age - 20_000, refreshEvidence = true)
            assertEquals(
                original.proposals,
                GildongiVehicleAgent().recommend(
                    original.input.copy(snapshot = f.trip, observedAt = f.time),
                ).proposals,
            )
            f.owner.read()
            f.owner.findPlace()
            if (age <= 30_000) {
                assertEquals("요청 후 ${age}ms의 낭독", 1, f.reads)
                assertEquals(listOf(PlaceRequest.CAFE), f.lookups)
            } else {
                assertEquals("요청 후 ${age}ms의 낭독", 0, f.reads)
                assertTrue(f.lookups.isEmpty())
            }
            f.owner.onTripUpdated()
            assertEquals(
                if (age <= 30_000) VehicleAdvicePhase.READY else VehicleAdvicePhase.CHANGED,
                f.owner.state.value.phase,
            )
        }
    }

    // 검증: 결과 자체는 아직 30초 이내여도 차량 근거가 25,001ms 지나면 낭독·조회가 막히고 정확히 25초까지는 허용한다.
    @Test
    fun vehicleEvidenceCanExpireBeforeTheRecommendationResult() {
        for (age in listOf(25_000L, 25_001L)) {
            val f = Fixture()
            f.owner.request()
            assertEquals(VehicleAdvicePhase.READY, f.owner.state.value.phase)
            f.advance(age)
            f.owner.read()
            f.owner.findPlace()
            if (age == 25_000L) {
                assertEquals(1, f.reads)
                assertEquals(listOf(PlaceRequest.CAFE), f.lookups)
            } else {
                assertEquals(0, f.reads)
                assertTrue(f.lookups.isEmpty())
            }
            f.owner.onTripUpdated()
            assertEquals(
                if (age == 25_000L) VehicleAdvicePhase.READY else VehicleAdvicePhase.CHANGED,
                f.owner.state.value.phase,
            )
        }
    }

    // 검증: 활성 여정이 없으면 맥락을 요구하고 음성 허용값이 false일 때 낭독을 막으며 true 복구 후 명시 낭독을 허용한다.
    // 범위: 주입한 speechAllowed 계약을 검사한다. 실제 내비 안내·음성 포커스에서 이 허용값을 계산하는 연결은 포함하지 않는다.
    @Test
    fun noActiveJourneyAsksForContextAndSpeechPermissionBlocksReading() {
        val f = Fixture()
        val active = f.trip
        f.trip =
            f.trip.copy(
                journey = f.trip.journey.copy(
                    phase = JourneyEntryPhase.AWAITING_NEW,
                    context = null,
                ),
            )
        f.owner.request()
        assertEquals(VehicleAdvicePhase.NEEDS_CONTEXT, f.owner.state.value.phase)
        f.trip = active
        f.speechAllowed = false
        f.owner.request()
        f.owner.read()
        assertEquals(0, f.reads)
        f.speechAllowed = true
        f.owner.onTripUpdated()
        f.owner.read()
        assertEquals(1, f.reads)
    }

    private class Fixture {
        var time = TripTime(100_000, 1_700_000_000_000)
        var parked = true
        var speechAllowed = true
        var reads = 0
        val lookups = mutableListOf<PlaceRequest>()
        var trip = TripSnapshot(
            TripJourney(JourneyEntryPhase.ACTIVE, "journey", JourneyContext("여행 중", 1), 1, null),
            session = 1,
            collecting = true,
            vehicle = VehicleSnapshot(
                advice = VehicleAdviceSnapshot(
                    drivingMinutes = VehicleSignal(130, SignalStatus.AVAILABLE, time.elapsedMillis),
                ),
            ),
        )
        val owner = GildongiVehicleRecommendations(
            GildongiVehicleAgent(),
            { trip },
            { time },
            { parked },
            { speechAllowed },
            { _, allowed -> if (allowed()) reads++ },
            { kind, revision ->
                assertEquals(1L, revision)
                lookups += kind
            },
        )

        fun advance(millis: Long, refreshEvidence: Boolean = false) {
            time = TripTime(time.elapsedMillis + millis, time.utcMillis + millis)
            if (refreshEvidence) {
                trip = trip.copy(
                    vehicle = trip.vehicle.copy(
                        advice = trip.vehicle.advice.copy(
                            drivingMinutes = trip.vehicle.advice.drivingMinutes.copy(
                                updatedAtMillis = time.elapsedMillis,
                            ),
                        ),
                    ),
                )
            }
        }
    }
}
