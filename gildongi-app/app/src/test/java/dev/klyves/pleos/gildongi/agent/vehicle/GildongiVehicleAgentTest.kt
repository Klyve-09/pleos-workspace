package dev.klyves.pleos.gildongi.agent.vehicle

import dev.klyves.pleos.gildongi.agent.contract.GildongiJourneySession
import dev.klyves.pleos.gildongi.agent.contract.GildongiVehicleAgentInput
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

class GildongiVehicleAgentTest {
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

    @Test
    fun energyConcernSuppressesAllAdditionalDrivingSuggestions() {
        val vehicle = VehicleSnapshot(
            batteryPercent = signal(20),
            advice = VehicleAdviceSnapshot(
                drivingMinutes = signal(150),
                occupiedSeatAreas = signal(3),
                wipersActive = signal(true),
            ),
        )
        val proposals = kinds(vehicle, seconds = 4_000)
        assertEquals(listOf(VehicleAdviceKind.ENERGY_BEFORE_DETOUR), proposals)
        assertEquals(listOf(VehicleAdviceKind.ENERGY_BEFORE_COMMUTE), kinds(vehicle, "출근 중", 4_000))
    }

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

    @Test
    fun maintenanceConcernsTakePrecedenceOverLeisureAndParking() {
        val vehicle = VehicleSnapshot(
            advice = VehicleAdviceSnapshot(
                brakeFluid = signal(VehicleFluidLevel.LOW),
                engineOil = signal(VehicleFluidLevel.HIGH),
                drivingMinutes = signal(150),
                occupiedSeatAreas = signal(4),
            ),
        )
        assertEquals(
            listOf(VehicleAdviceKind.BRAKE_INSPECTION, VehicleAdviceKind.OIL_INSPECTION),
            kinds(vehicle, "출근 중", 300),
        )
    }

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

    @Test
    fun windowAndWiperEvidenceProduceAnActionWithoutClaimingWeather() {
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
        assertTrue(kinds(VehicleSnapshot(), "당일치기 여행, 숙박 없이", 600).isEmpty())
    }

    @Test
    fun comfortAndCompanionProposalsRequireActualEvidence() {
        assertEquals(
            listOf(VehicleAdviceKind.COOL_CABIN, VehicleAdviceKind.GROUP_BREAK),
            kinds(
                VehicleSnapshot(
                    advice = VehicleAdviceSnapshot(
                        cabinCelsius = signal(30f),
                        occupiedSeatAreas = signal(2),
                    ),
                ),
            ),
        )
        assertEquals(
            listOf(VehicleAdviceKind.WARM_CABIN),
            kinds(VehicleSnapshot(advice = VehicleAdviceSnapshot(cabinCelsius = signal(10f)))),
        )
        assertEquals(
            listOf(VehicleAdviceKind.CLOSE_DOORS),
            kinds(VehicleSnapshot(advice = VehicleAdviceSnapshot(doorsOpen = signal(true)))),
        )
    }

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

    @Test
    fun explicitCompanionsAndExclusionsDoNotNeedAnUnreliableSeatSignal() {
        assertEquals(listOf(VehicleAdviceKind.GROUP_BREAK), kinds(VehicleSnapshot(), "가족과 여행 중"))
        assertTrue(kinds(VehicleSnapshot(), "가족 없이 혼자 여행 중").isEmpty())
        assertTrue(kinds(VehicleSnapshot(), "숙박은 필요없는 여행 중", 300).isEmpty())
        val sdkUnavailable = input(VehicleSnapshot()).let {
            it.copy(snapshot = it.snapshot.copy(observedDrivingMillis = 120 * 60_000L))
        }
        assertEquals(
            VehicleAdviceKind.REST_BEFORE_CONTINUING,
            GildongiVehicleAgent().recommend(sdkUnavailable).proposals.first().kind,
        )
    }

    @Test
    fun oneRequestReturnsAtMostFourDistinctActionsAndKeepsEnergyAheadOfComfort() {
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
    private companion object {
        const val NOW = 100_000L
    }
}
