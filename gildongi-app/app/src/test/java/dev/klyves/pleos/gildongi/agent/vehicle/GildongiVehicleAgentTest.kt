package dev.klyves.pleos.gildongi.agent.vehicle

import dev.klyves.pleos.gildongi.agent.contract.GildongiJourneySession
import dev.klyves.pleos.gildongi.agent.contract.GildongiVehicleAgentInput
import dev.klyves.pleos.gildongi.agent.contract.PlaceRequest
import dev.klyves.pleos.gildongi.agent.contract.VehicleAdviceEvidence
import dev.klyves.pleos.gildongi.agent.contract.VehicleAdviceKind
import dev.klyves.pleos.gildongi.context.journey.JourneyContext
import dev.klyves.pleos.gildongi.context.journey.JourneyEntryPhase
import dev.klyves.pleos.gildongi.context.model.TripDestination
import dev.klyves.pleos.gildongi.context.model.TripJourney
import dev.klyves.pleos.gildongi.context.model.TripNavigation
import dev.klyves.pleos.gildongi.context.model.TripRouteProgress
import dev.klyves.pleos.gildongi.context.model.TripSignal
import dev.klyves.pleos.gildongi.context.model.TripSnapshot
import dev.klyves.pleos.gildongi.context.model.TripTime
import dev.klyves.pleos.vehicle.SignalStatus
import dev.klyves.pleos.vehicle.VehicleAdviceSnapshot
import dev.klyves.pleos.vehicle.VehicleFluidLevel
import dev.klyves.pleos.vehicle.VehicleSignal
import dev.klyves.pleos.vehicle.VehicleSnapshot
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 범위: 실제 차량 Agent에 고정 시각·차량·경로 상태를 직접 넣는 규칙 테스트다. SDK 수집·사용자 요청 허용·출력 문구는 검사하지 않는다.
// 범위: 주행 시간·액체 상태 등은 해당 신호가 지원된다는 가정이며 현재 에뮬레이터의 지원 여부를 증명하지 않는다.
class GildongiVehicleAgentTest {
    // 검증: 주입한 이동 시간 130분에서 남은 안내 600초는 도착 후 휴식, 601초 또는 안내 없음은 계속 이동 전 휴식을 제안한다.
    @Test
    fun longDrivingRecommendsADifferentActionWhenArrivalIsClose() {
        val vehicle = VehicleSnapshot(advice = VehicleAdviceSnapshot(drivingMinutes = signal(130)))
        assertEquals(VehicleAdviceKind.REST_AFTER_ARRIVAL, kinds(vehicle, seconds = 600).first())
        assertEquals(
            VehicleAdviceKind.REST_BEFORE_CONTINUING,
            kinds(vehicle, seconds = 601).first(),
        )
        assertEquals(VehicleAdviceKind.REST_BEFORE_CONTINUING, kinds(vehicle).first())
    }

    // 검증: 이동 90분·남은 안내 4,000초일 때 한국 시각 23시 여행은 야간 휴식, 주간 여행·출근은 휴식 일정 준비를 우선한다.
    // 범위: 야간 시작·종료 경계인 22시·06시 대신 주간 12시와 야간 23시의 대표값을 사용한다.
    @Test
    fun nightTravelConsidersLodgingWhileCommuteKeepsABreak() {
        val vehicle = VehicleSnapshot(advice = VehicleAdviceSnapshot(drivingMinutes = signal(90)))
        assertEquals(
            VehicleAdviceKind.NIGHT_REST,
            kinds(vehicle, seconds = 4_000, night = true).first(),
        )
        assertEquals(
            VehicleAdviceKind.PLAN_LONG_TRIP_BREAK,
            kinds(vehicle, seconds = 4_000).first(),
        )
        assertEquals(
            VehicleAdviceKind.PLAN_LONG_TRIP_BREAK,
            kinds(vehicle, "출근 중", 4_000, true).first(),
        )
        assertTrue(kinds(vehicle, seconds = 3_599, night = true).isEmpty())
    }

    // 검증: 잔량 20%를 주입하면 장시간 이동·와이퍼 등의 근거가 있어도 여행·출근별 에너지 준비만 제안한다.
    @Test
    fun energyConcernSuppressesAllAdditionalDrivingSuggestions() {
        val vehicle = VehicleSnapshot(
            batteryPercent = signal(20),
            advice = VehicleAdviceSnapshot(
                drivingMinutes = signal(150),
                occupiedSeatAreas = unsupportedSeats(),
                wipersActive = signal(true),
            ),
        )
        val proposals = kinds(vehicle, seconds = 4_000)
        assertEquals(listOf(VehicleAdviceKind.ENERGY_BEFORE_DETOUR), proposals)
        assertEquals(listOf(VehicleAdviceKind.ENERGY_BEFORE_COMMUTE), kinds(vehicle, "출근 중", 4_000))
    }

    // 검증: 주행 가능 거리 9km와 남은 거리 10km가 함께 있을 때 부족을 제안하고 안내 또는 경로 품질이 없으면 제안하지 않는다.
    @Test
    fun rangeAndCurrentRouteAreRequiredToClaimARouteShortfall() {
        val vehicle = VehicleSnapshot(rangeMeters = signal(9_000f))
        assertEquals(
            VehicleAdviceKind.ENERGY_ROUTE_SHORTFALL,
            kinds(vehicle, seconds = 1_000).first(),
        )
        assertTrue(kinds(vehicle).isEmpty())
        val stale = input(vehicle, seconds = 1_000).let {
            it.copy(snapshot = it.snapshot.copy(quality = emptyMap()))
        }
        assertTrue(GildongiVehicleAgent().recommend(stale).proposals.isEmpty())
    }

    // 검증: 브레이크액 부족·엔진오일 과다 신호가 있으면 휴식·도착 주차보다 두 점검 제안만 우선한다.
    @Test
    fun maintenanceConcernsTakePrecedenceOverLeisureAndParking() {
        val vehicle = VehicleSnapshot(
            advice = VehicleAdviceSnapshot(
                brakeFluid = signal(VehicleFluidLevel.LOW),
                engineOil = signal(VehicleFluidLevel.HIGH),
                drivingMinutes = signal(150),
                occupiedSeatAreas = unsupportedSeats(),
            ),
        )
        assertEquals(
            listOf(VehicleAdviceKind.BRAKE_INSPECTION, VehicleAdviceKind.OIL_INSPECTION),
            kinds(vehicle, "출근 중", 300),
        )
    }

    // 검증: 워셔액 부족에서 여행·출퇴근에 맞는 보충 준비를 고르고 와이퍼 작동이 있으면 해당 준비를 우선한다.
    @Test
    fun washerRecommendationsCombineWiperAndJourneyContext() {
        val advice = VehicleAdviceSnapshot(washerFluidLow = signal(true))
        assertEquals(
            VehicleAdviceKind.WASHER_BEFORE_TRAVEL,
            kinds(VehicleSnapshot(advice = advice)).first(),
        )
        assertEquals(
            VehicleAdviceKind.WASHER_BEFORE_COMMUTE,
            kinds(VehicleSnapshot(advice = advice), "퇴근 중").first(),
        )
        val wiping = VehicleSnapshot(advice = advice.copy(wipersActive = signal(true)))
        assertEquals(VehicleAdviceKind.WASHER_BEFORE_WIPING, kinds(wiping).first())
    }

    // 검증: 창문 열림과 와이퍼 작동이 함께 있으면 여행·출근 모두 창문 확인 제안만 반환한다.
    // 범위: 행동 종류만 비교하며 실제 날씨나 출력 문구는 검사하지 않는다.
    @Test
    fun windowAndWiperEvidenceSuppressesAdditionalDrivingSuggestions() {
        val vehicle =
            VehicleSnapshot(
                advice = VehicleAdviceSnapshot(
                    windowsOpen = signal(true),
                    wipersActive = signal(true),
                ),
            )
        assertEquals(
            listOf(VehicleAdviceKind.CLOSE_WINDOWS),
            kinds(vehicle),
        )
        assertEquals(listOf(VehicleAdviceKind.CLOSE_WINDOWS), kinds(vehicle, "출근 중", 2_000))
    }

    // 검증: 출근의 안내 없음·도착 임박과 숙박 여행의 도착 임박에 서로 다른 행동 종류를 반환하고 당일치기 숙박은 제외한다.
    // 범위: 행동의 lookup 유형까지 확인하며 실제 SDK 장소 조회는 실행하지 않는다.
    @Test
    fun arrivingCommuteAndOvernightTravelUseDifferentLookupActions() {
        assertEquals(
            listOf(VehicleAdviceKind.COMMUTE_DESTINATION),
            kinds(VehicleSnapshot(), "출근 중"),
        )
        assertEquals(
            listOf(VehicleAdviceKind.ARRIVAL_PARKING),
            kinds(VehicleSnapshot(), "퇴근 중", 600),
        )
        assertEquals(
            listOf(VehicleAdviceKind.OVERNIGHT_STAY),
            kinds(VehicleSnapshot(), "군산으로 1박 여행 중", 600),
        )
        assertEquals(PlaceRequest.PARKING, kinds(VehicleSnapshot(), "퇴근 중", 600).single().lookup)
        assertEquals(
            PlaceRequest.LODGING,
            kinds(VehicleSnapshot(), "군산으로 1박 여행 중", 600).single().lookup,
        )
        assertTrue(kinds(VehicleSnapshot(), "당일치기 여행, 숙박 없이", 600).isEmpty())
    }

    // 검증: 현재 수집기의 좌석 미지원 상태에서 실내 30°C·10°C와 문 열림에 맞는 행동만 제안하고 동행을 추정하지 않는다.
    @Test
    fun comfortProposalsDoNotInferCompanionsFromUnsupportedSeats() {
        val result = GildongiVehicleAgent().recommend(
            input(
                VehicleSnapshot(
                    advice = VehicleAdviceSnapshot(
                        cabinCelsius = signal(30f),
                        occupiedSeatAreas = unsupportedSeats(),
                    ),
                ),
            ),
        )
        assertEquals(listOf(VehicleAdviceKind.COOL_CABIN), result.proposals.map { it.kind })
        assertEquals(setOf(VehicleAdviceEvidence.CABIN), result.availableEvidence)
        assertEquals(
            listOf(VehicleAdviceKind.WARM_CABIN),
            kinds(VehicleSnapshot(advice = VehicleAdviceSnapshot(cabinCelsius = signal(10f)))),
        )
        assertEquals(
            listOf(VehicleAdviceKind.CLOSE_DOORS),
            kinds(VehicleSnapshot(advice = VehicleAdviceSnapshot(doorsOpen = signal(true)))),
        )
    }

    // 검증: 좌석을 지원한다는 가정에서만 착석 두 자리가 동행 휴식 제안의 근거가 된다.
    // 범위: 현재 VehicleAdviceReader는 좌석을 UNSUPPORTED로 보내므로 이 입력은 실제 수집 경로와 분리된 Agent 계약이다.
    @Test
    fun supportedSeatFixtureProducesAGroupBreakWithSeatEvidence() {
        val result = GildongiVehicleAgent().recommend(
            input(VehicleSnapshot(advice = VehicleAdviceSnapshot(occupiedSeatAreas = signal(2)))),
        )
        assertEquals(listOf(VehicleAdviceKind.GROUP_BREAK), result.proposals.map { it.kind })
        assertEquals(setOf(VehicleAdviceEvidence.SEATS), result.proposals.single().evidence)
        assertEquals(setOf(VehicleAdviceEvidence.SEATS), result.availableEvidence)
    }

    // 검증: 좌석 값이 남아 있어도 상태가 UNSUPPORTED이면 동행 제안과 좌석 근거를 모두 제외한다.
    @Test
    fun unsupportedSeatValuesCannotBecomeCompanionEvidence() {
        val result = GildongiVehicleAgent().recommend(
            input(
                VehicleSnapshot(
                    advice = VehicleAdviceSnapshot(
                        occupiedSeatAreas = VehicleSignal(2, SignalStatus.UNSUPPORTED, NOW),
                    ),
                ),
            ),
        )
        assertTrue(result.proposals.isEmpty())
        assertFalse(VehicleAdviceEvidence.SEATS in result.availableEvidence)
    }

    // 검증: 현재 수집기처럼 좌석이 미지원일 때 가족 동행 문장은 휴식을 제안하고 혼자·숙박 제외 표현은 해당 제안을 억제한다.
    @Test
    fun explicitCompanionsAndExclusionsDoNotNeedAnUnreliableSeatSignal() {
        val vehicle = VehicleSnapshot(
            advice = VehicleAdviceSnapshot(occupiedSeatAreas = unsupportedSeats()),
        )
        assertEquals(
            listOf(VehicleAdviceKind.GROUP_BREAK),
            kinds(vehicle, "가족과 여행 중"),
        )
        assertTrue(kinds(vehicle, "가족 없이 혼자 여행 중").isEmpty())
        assertTrue(kinds(vehicle, "숙박은 필요없는 여행 중", 300).isEmpty())
        val result = GildongiVehicleAgent().recommend(input(vehicle, "가족과 여행 중"))
        assertFalse(VehicleAdviceEvidence.SEATS in result.availableEvidence)
        assertTrue(result.proposals.single().evidence.isEmpty())
    }

    // 검증: SDK 이동 시간 미지원 상태에서 관측 이동 시간 120분을 사용해 계속 이동 전 휴식을 제안한다.
    // 범위: observedDrivingMillis를 직접 넣으므로 실제 차속 수집부터 시간 누적·Agent 전달까지 연결한 검증은 아니다.
    @Test
    fun observedDrivingTimeSuppliesEvidenceWhenSdkDrivingTimeIsUnsupported() {
        val sdkUnavailable = input(
            VehicleSnapshot(
                advice = VehicleAdviceSnapshot(
                    drivingMinutes = VehicleSignal(status = SignalStatus.UNSUPPORTED),
                ),
            ),
        ).let {
            it.copy(snapshot = it.snapshot.copy(observedDrivingMillis = 120 * 60_000L))
        }
        val result = GildongiVehicleAgent().recommend(sdkUnavailable)
        assertEquals(VehicleAdviceKind.REST_BEFORE_CONTINUING, result.proposals.single().kind)
        assertEquals(
            setOf(VehicleAdviceEvidence.DRIVING_TIME),
            result.proposals.single().evidence,
        )
    }

    // 검증: 이동 시간 신호가 누락·미지원·25초 초과·미래 시각이면 행동 제안과 사용 가능한 근거를 모두 비운다.
    // 범위: 이 네 상태 조합은 이동 시간 한 종류에 적용하며 모든 차량 신호의 오류 조합을 순회하지 않는다.
    @Test
    fun missingUnsupportedStaleAndFutureSignalsNeverBecomeRecommendations() {
        val variants = listOf(
            VehicleSignal<Int>(),
            VehicleSignal(180, SignalStatus.UNSUPPORTED, NOW),
            VehicleSignal(180, SignalStatus.AVAILABLE, NOW - 25_001),
            VehicleSignal(180, SignalStatus.AVAILABLE, NOW + 1),
        )
        for (signal in variants) {
            val result = GildongiVehicleAgent().recommend(
                input(VehicleSnapshot(advice = VehicleAdviceSnapshot(drivingMinutes = signal))),
            )
            assertTrue(result.proposals.isEmpty())
            assertTrue(result.availableEvidence.isEmpty())
        }
    }

    // 검증: 여러 근거가 동시에 있을 때 서로 다른 행동 네 개를 반환하며 에너지·창문 행동이 모두 있고 에너지가 앞서는지 확인한다.
    @Test
    fun oneRequestReturnsAtMostFourDistinctActionsAndKeepsEnergyAheadOfWindowAdvice() {
        val vehicle =
            VehicleSnapshot(
                batteryPercent = signal(10),
                advice = VehicleAdviceSnapshot(
                    doorsOpen = signal(true),
                    washerFluidLow = signal(true),
                    windowsOpen = signal(true),
                    wipersActive = signal(true),
                    cabinCelsius = signal(40f),
                ),
            )
        val result = kinds(vehicle)
        assertEquals(4, result.size)
        assertEquals(4, result.distinct().size)
        assertTrue(VehicleAdviceKind.ENERGY_BEFORE_DETOUR in result)
        assertTrue(VehicleAdviceKind.CLOSE_WINDOWS in result)
        assertTrue(
            result.indexOf(VehicleAdviceKind.ENERGY_BEFORE_DETOUR) <
                result.indexOf(VehicleAdviceKind.CLOSE_WINDOWS),
        )
        assertFalse(result.any { it.lookup != null })
    }

    private fun kinds(
        vehicle: VehicleSnapshot,
        text: String = "군산으로 여행 중",
        seconds: Int? = null,
        night: Boolean = false,
    ) = GildongiVehicleAgent().recommend(input(vehicle, text, seconds, night)).proposals.map {
        it.kind
    }

    private fun input(
        vehicle: VehicleSnapshot,
        text: String = "군산으로 여행 중",
        seconds: Int? = null,
        night: Boolean = false,
    ): GildongiVehicleAgentInput {
        val utc = Instant.parse(
            if (night) "2026-11-13T14:00:00Z" else "2026-11-13T03:00:00Z",
        ).toEpochMilli()
        val trip = TripSnapshot(
            TripJourney(JourneyEntryPhase.ACTIVE, "journey", JourneyContext(text, 1), 1, null),
            session = 1,
            collecting = true,
            vehicle = vehicle,
            navigation = TripNavigation(
                status = SignalStatus.AVAILABLE,
                routeRevision = 1,
                guiding = seconds != null,
                destination = TripDestination("군산시청", 35.967, 126.737),
                progress = seconds?.let { TripRouteProgress(1, 10_000, it, utc, NOW) },
            ),
            quality = mapOf(TripSignal.ROUTE_PROGRESS to SignalStatus.AVAILABLE),
        )
        return GildongiVehicleAgentInput(
            GildongiJourneySession.from(trip)!!,
            trip,
            TripTime(NOW, utc),
        )
    }

    private fun <T> signal(value: T) = VehicleSignal(value, SignalStatus.AVAILABLE, NOW)
    private fun unsupportedSeats() = VehicleSignal<Int>(status = SignalStatus.UNSUPPORTED)
    private companion object {
        const val NOW = 100_000L
    }
}
