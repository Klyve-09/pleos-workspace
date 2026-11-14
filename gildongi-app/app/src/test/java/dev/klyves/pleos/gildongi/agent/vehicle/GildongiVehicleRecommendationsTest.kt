package dev.klyves.pleos.gildongi.agent.vehicle

import dev.klyves.pleos.gildongi.agent.contract.PlaceRequest
import dev.klyves.pleos.gildongi.agent.contract.VehicleAdviceKind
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

// 범위: 실제 실행 객체와 Agent에 고정 여정·차량 관측을 넣는다. SDK·장소 Runner·TTS는 호출 기록으로 대체한다.
class GildongiVehicleRecommendationsTest {
    @Test
    fun previousJourneyConfirmationIsDistinctFromMissingContextAndActivatesWithoutATap() {
        val f = Fixture()
        val active = f.trip
        f.trip = active.copy(
            journey = active.journey.copy(
                phase = JourneyEntryPhase.CONFIRMING_PREVIOUS,
                context = null,
            ),
        )
        f.owner.onTripUpdated()
        assertEquals(VehicleAdvicePhase.CONFIRMING_PREVIOUS, f.owner.state.value.phase)
        assertNull(f.owner.state.value.result)
        f.trip = active
        f.owner.onTripUpdated()
        assertEquals(VehicleAdvicePhase.READY, f.owner.state.value.phase)
        assertTrue(f.owner.canAnnounce(f.owner.state.value))
    }

    @Test
    fun automaticSpeechRechecksEvidenceCollectionAndEmptyResultPhase() {
        val f = Fixture()
        f.trip = f.trip.copy(
            vehicle = VehicleSnapshot(
                batteryPercent = VehicleSignal.received(62, f.time.elapsedMillis),
            ),
        )
        f.owner.onTripUpdated()
        val noProposal = f.owner.state.value
        assertTrue(f.owner.canAnnounce(noProposal))
        f.trip = f.trip.copy(vehicle = VehicleSnapshot())
        assertEquals(false, f.owner.canAnnounce(noProposal))
        f.owner.onTripUpdated()
        val unavailable = f.owner.state.value
        assertTrue(f.owner.canAnnounce(unavailable))
        f.trip = f.trip.copy(collecting = false)
        assertEquals(false, f.owner.canAnnounce(unavailable))
    }

    // 검증: 정차 관측만으로 행동을 표시하되 장소 조회·낭독은 사용자의 후속 선택에서만 실행한다.
    @Test
    fun parkedObservationsAutomaticallyShowAdviceWithoutSpeechOrLookup() {
        val f = Fixture()
        f.owner.onTripUpdated()
        assertEquals(VehicleAdvicePhase.READY, f.owner.state.value.phase)
        assertTrue(f.lookups.isEmpty())
        assertEquals(0, f.reads)
        f.owner.findPlace()
        assertEquals(listOf(PlaceRequest.CAFE), f.lookups)
    }

    // 검증: 주행 중 음성용 행동은 유지하지만 오래된 화면 동작까지 모두 정차 조건을 다시 검사한다.
    @Test
    fun drivingKeepsAutomaticAdviceButBlocksAllScreenActionsUntilParking() {
        val f = Fixture()
        f.owner.onTripUpdated()
        val parkedAdvice = f.owner.automaticAdvice
        f.parked = false
        f.owner.read()
        f.owner.findPlace()
        f.owner.next()
        f.owner.onTripUpdated()
        assertEquals(VehicleAdvicePhase.READY, f.owner.state.value.phase)
        assertFalse(f.owner.state.value.canRead)
        assertTrue(f.owner.canAnnounce(parkedAdvice))
        f.owner.read()
        f.owner.findPlace()
        f.owner.next()
        assertTrue(f.lookups.isEmpty())
        assertEquals(0, f.reads)
        f.parked = true
        f.owner.onTripUpdated()
        assertEquals(VehicleAdvicePhase.READY, f.owner.state.value.phase)
        assertTrue(f.lookups.isEmpty())
        assertEquals(0, f.reads)
        f.owner.findPlace()
        assertEquals(listOf(PlaceRequest.CAFE), f.lookups)
    }

    @Test
    fun unsafeOrUnknownVehicleStateRevokesSpeechAndClearsTheAssessment() {
        val f = Fixture()
        f.owner.onTripUpdated()
        val original = f.owner.automaticAdvice
        f.adviceAllowed = false
        assertFalse(f.owner.canAnnounce(original))
        f.owner.read()
        f.owner.findPlace()
        f.owner.onTripUpdated()
        assertEquals(VehicleAdvicePhase.IDLE, f.owner.state.value.phase)
        assertTrue(f.lookups.isEmpty())
        assertEquals(0, f.reads)
    }

    @Test
    fun emptyAssessmentCanExplainItselfOnlyWhileParked() {
        val f = Fixture()
        for (vehicle in listOf(
            VehicleSnapshot(batteryPercent = VehicleSignal.received(62, f.time.elapsedMillis)),
            VehicleSnapshot(),
        )) {
            f.parked = true
            f.trip = f.trip.copy(vehicle = vehicle)
            f.owner.onTripUpdated()
            val output = f.owner.automaticAdvice
            assertTrue(f.owner.canAnnounce(output))
            f.parked = false
            assertFalse(f.owner.canAnnounce(output))
            f.owner.onTripUpdated()
            assertFalse(f.owner.canAnnounce(f.owner.automaticAdvice))
        }
    }

    // 검증: 수집을 중단한 화면에서는 정차 허용 캐시가 남아도 결과를 다시 만들지 않는다.
    @Test
    fun stoppedCollectionCannotRepublishAdviceEvenIfTheParkedPredicateIsStillTrue() {
        val f = Fixture()
        f.owner.onTripUpdated()
        f.owner.clear()
        f.trip = f.trip.copy(collecting = false)
        f.owner.onTripUpdated()
        assertEquals(VehicleAdvicePhase.IDLE, f.owner.state.value.phase)
        assertNull(f.owner.state.value.proposal)
        assertTrue(f.lookups.isEmpty())
        assertEquals(0, f.reads)
    }

    // 검증: 근거 소실은 이전 동작을 즉시 거절하고, 다음 관측에서 정보 없음 상태로 자동 전환한다.
    @Test
    fun missingEvidenceBlocksAnOldActionAndAutomaticallyShowsUnavailable() {
        val f = Fixture()
        f.owner.onTripUpdated()
        f.trip = f.trip.copy(vehicle = VehicleSnapshot())
        f.owner.findPlace()
        assertTrue(f.lookups.isEmpty())
        f.owner.onTripUpdated()
        assertEquals(VehicleAdvicePhase.UNAVAILABLE, f.owner.state.value.phase)
        assertNull(f.owner.state.value.proposal)
    }

    // 검증: 여정·수집·접수·경로 변경 뒤 이전 동작은 거절하고, 새 관측은 새 세션의 행동으로 갱신한다.
    @Test
    fun newSessionsRejectOldActionsAndReassessWithoutStartingSpeechOrLookup() {
        for (change in listOf<(Fixture) -> Unit>(
            { it.trip = it.trip.copy(session = 2) },
            { it.trip = it.trip.copy(journey = it.trip.journey.copy(id = "new-journey")) },
            { it.trip = it.trip.copy(journey = it.trip.journey.copy(revision = 2)) },
            { it.trip = it.trip.copy(navigation = it.trip.navigation.copy(routeRevision = 2)) },
        )) {
            val f = Fixture()
            f.owner.onTripUpdated()
            val original = requireNotNull(f.owner.state.value.result)
            change(f)
            f.owner.read()
            f.owner.findPlace()
            assertEquals(0, f.reads)
            assertTrue(f.lookups.isEmpty())
            f.owner.onTripUpdated()
            assertEquals(VehicleAdvicePhase.READY, f.owner.state.value.phase)
            assertNotEquals(original.input.session, f.owner.state.value.result?.input?.session)
            assertTrue(f.lookups.isEmpty())
            assertEquals(0, f.reads)
        }
    }

    // 검증: 동일한 관측은 결과를 계속 새로 만들지 않으며 30초가 지나면 새 평가를 표시한다. 이전 동작의 수명도 재검사한다.
    @Test
    fun identicalObservationsKeepTheAssessmentUntilItsThirtySecondRefresh() {
        for (age in listOf(29_999L, 30_000L, 30_001L)) {
            val f = Fixture()
            f.owner.onTripUpdated()
            val original = requireNotNull(f.owner.state.value.result)
            repeat(2) {
                f.advance(10_000, refreshEvidence = true)
                f.owner.onTripUpdated()
                assertEquals(original, f.owner.state.value.result)
            }
            f.advance(age - 20_000, refreshEvidence = true)
            f.owner.read()
            assertEquals(if (age <= 30_000) 1 else 0, f.reads)
            f.owner.onTripUpdated()
            val current = requireNotNull(f.owner.state.value.result)
            assertEquals(VehicleAdvicePhase.READY, f.owner.state.value.phase)
            assertEquals(
                if (age <= 30_000) original.input.observedAt else f.time,
                current.input.observedAt,
            )
            assertTrue(f.lookups.isEmpty())
        }
    }

    // 검증: 결과가 30초 이내라도 25초를 넘긴 차량 근거는 사용하지 않고 정보 없음으로 자동 갱신한다.
    @Test
    fun expiredVehicleEvidenceAutomaticallyReplacesAdviceWithUnavailable() {
        for (age in listOf(25_000L, 25_001L)) {
            val f = Fixture()
            f.owner.onTripUpdated()
            f.advance(age)
            f.owner.read()
            assertEquals(if (age == 25_000L) 1 else 0, f.reads)
            f.owner.onTripUpdated()
            assertEquals(
                if (age == 25_000L) VehicleAdvicePhase.READY else VehicleAdvicePhase.UNAVAILABLE,
                f.owner.state.value.phase,
            )
            assertTrue(f.lookups.isEmpty())
        }
    }

    // 검증: 활성 여정과 음성 허용 여부를 재검사하고 맥락·음성 허용 복구 시에도 먼저 발화하지 않는다.
    @Test
    fun contextAndSpeechAvailabilityUpdateAutomaticallyButReadingRemainsExplicit() {
        val f = Fixture()
        val active = f.trip
        f.trip = f.trip.copy(
            journey = f.trip.journey.copy(phase = JourneyEntryPhase.AWAITING_NEW, context = null),
        )
        f.owner.onTripUpdated()
        assertEquals(VehicleAdvicePhase.NEEDS_CONTEXT, f.owner.state.value.phase)
        f.trip = active
        f.speechAllowed = false
        f.owner.onTripUpdated()
        f.owner.read()
        assertEquals(0, f.reads)
        f.speechAllowed = true
        f.owner.onTripUpdated()
        assertEquals(0, f.reads)
        f.owner.read()
        assertEquals(1, f.reads)
    }

    // 검증: 정상 범위의 유효 차량 정보가 있으면 정보 없음 대신 추가 제안 없음으로 표시한다.
    @Test
    fun healthyVehicleAutomaticallyShowsNoProposal() {
        val f = Fixture()
        f.trip = f.trip.copy(
            vehicle = VehicleSnapshot(
                batteryPercent = VehicleSignal.received(62, f.time.elapsedMillis),
            ),
        )
        f.owner.onTripUpdated()
        assertEquals(VehicleAdvicePhase.NO_PROPOSAL, f.owner.state.value.phase)
        assertNull(f.owner.state.value.proposal)
        assertTrue(f.lookups.isEmpty())
        assertEquals(0, f.reads)
    }

    // 검증: 같은 제안 목록의 관측/30초 재평가는 선택한 항목을 보존하고 새 우선 행동이 생기면 첫 제안으로 전환한다.
    @Test
    fun stableAdvicePreservesTheSelectedItemButNewProposalsUseTheirPriority() {
        val f = Fixture()
        f.trip = f.trip.copy(
            vehicle = VehicleSnapshot(
                advice = VehicleAdviceSnapshot(
                    washerFluidLow = VehicleSignal.received(true, f.time.elapsedMillis),
                    cabinCelsius = VehicleSignal.received(35f, f.time.elapsedMillis),
                ),
            ),
        )
        f.owner.onTripUpdated()
        f.owner.next()
        val selected = f.owner.state.value.proposal
        assertEquals(VehicleAdviceKind.COOL_CABIN, selected?.kind)
        assertEquals(
            VehicleAdviceKind.WASHER_BEFORE_TRAVEL,
            f.owner.automaticAdvice.proposal?.kind,
        )
        assertTrue(f.owner.canAnnounce(f.owner.automaticAdvice))
        assertFalse(f.owner.canAnnounce(f.owner.state.value))
        f.parked = false
        f.owner.next()
        assertEquals(selected, f.owner.state.value.proposal)
        f.parked = true
        f.advance(1_000, refreshEvidence = true)
        f.owner.onTripUpdated()
        assertEquals(selected, f.owner.state.value.proposal)
        f.advance(30_000, refreshEvidence = true)
        f.owner.onTripUpdated()
        assertEquals(selected, f.owner.state.value.proposal)
        assertEquals(f.time, f.owner.state.value.result?.input?.observedAt)
        f.trip = f.trip.copy(
            vehicle = f.trip.vehicle.copy(
                advice = f.trip.vehicle.advice.copy(
                    doorsOpen = VehicleSignal.received(true, f.time.elapsedMillis),
                ),
            ),
        )
        f.owner.onTripUpdated()
        assertEquals(VehicleAdviceKind.CLOSE_DOORS, f.owner.state.value.proposal?.kind)
        assertTrue(f.lookups.isEmpty())
        assertEquals(0, f.reads)
    }

    private class Fixture {
        var time = TripTime(100_000, 1_700_000_000_000)
        var parked = true
        var adviceAllowed = true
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
            { adviceAllowed },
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
                val advice = trip.vehicle.advice
                trip = trip.copy(
                    vehicle = trip.vehicle.copy(
                        advice = advice.copy(
                            drivingMinutes = advice.drivingMinutes.copy(
                                updatedAtMillis = time.elapsedMillis,
                            ),
                            washerFluidLow = advice.washerFluidLow.copy(
                                updatedAtMillis = time.elapsedMillis,
                            ),
                            cabinCelsius = advice.cabinCelsius.copy(
                                updatedAtMillis = time.elapsedMillis,
                            ),
                        ),
                    ),
                )
            }
        }
    }
}
