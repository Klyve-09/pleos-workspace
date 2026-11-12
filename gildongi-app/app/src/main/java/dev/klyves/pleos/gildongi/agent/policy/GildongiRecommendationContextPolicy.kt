package dev.klyves.pleos.gildongi.agent.policy

import dev.klyves.pleos.gildongi.agent.contract.GildongiJourneySession
import dev.klyves.pleos.gildongi.agent.contract.PlacePoint
import dev.klyves.pleos.gildongi.context.journey.JourneyEntryPhase
import dev.klyves.pleos.gildongi.context.model.TripMotion
import dev.klyves.pleos.gildongi.context.model.TripSignal
import dev.klyves.pleos.gildongi.context.model.TripSnapshot
import dev.klyves.pleos.gildongi.context.model.TripTime
import dev.klyves.pleos.vehicle.SignalStatus

/** Shared evidence checks, re-evaluated independently at request and output boundaries. */
internal object GildongiRecommendationContextPolicy {
    fun canInteract(trip: TripSnapshot, parked: Boolean): Boolean = parked &&
        trip.collecting && trip.motion == TripMotion.PARKED &&
        trip.journey.phase == JourneyEntryPhase.ACTIVE

    fun origin(trip: TripSnapshot, now: TripTime): PlacePoint? = trip.location.wgs84?.takeIf {
        trip.quality[TripSignal.LOCATION] == SignalStatus.AVAILABLE &&
            !trip.vehicleGps.blocksRouteDecisions && it.isFresh(now)
    }?.let { PlacePoint(it.latitude, it.longitude) }

    fun commuteDestination(trip: TripSnapshot): PlacePoint? {
        if (!trip.navigation.guiding ||
            (trip.routeProgress?.remainingSeconds ?: 0) <= 0
        ) {
            return null
        }
        return trip.navigation.destination?.let {
            PlacePoint(it.latitude, it.longitude)
        }?.takeIf { it.isValid }
    }

    fun hasCurrentSession(session: GildongiJourneySession, trip: TripSnapshot): Boolean =
        session == GildongiJourneySession.from(trip) && trip.motion != TripMotion.UNKNOWN &&
            trip.quality[TripSignal.UX_RESTRICTIONS] == SignalStatus.AVAILABLE
}
