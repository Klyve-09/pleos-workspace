package dev.klyves.pleos.gildongi.context.event

import dev.klyves.pleos.gildongi.context.model.EnergyReserveStatus
import dev.klyves.pleos.gildongi.context.model.EtaChangeStatus
import dev.klyves.pleos.gildongi.context.model.TripConflict
import dev.klyves.pleos.gildongi.context.model.TripRouteProgress
import dev.klyves.pleos.gildongi.context.model.TripSnapshot
import kotlin.math.abs

/** Retains evidence only within a single route and collection session. */
internal class RouteEventDetector {
    private data class EtaCandidate(val later: Boolean, val since: Long)

    data class Assessment(
        val eta: EtaChangeStatus,
        val energy: EnergyReserveStatus,
        val changes: List<TripChange>,
    )

    private var routeRevision: Long? = null
    private var etaBaseline: TripRouteProgress? = null
    private var lastEtaSample = Long.MIN_VALUE
    private var etaCandidate: EtaCandidate? = null
    private var lastEtaEvent: Long? = null
    private var etaStatus = EtaChangeStatus.HELD

    private var lowReserve = false
    private var reserveCandidateSince: Long? = null
    private var lastRangeAt = Long.MIN_VALUE
    private var lastReserveProgressAt = Long.MIN_VALUE
    private var reserveStatus = EnergyReserveStatus.HELD

    fun evaluate(state: TripSnapshot, parkConflictConfirmed: Boolean): Assessment {
        val route = state.navigation.routeRevision
        if (routeRevision != route) resetRoute(route)
        val progress = state.routeProgress?.takeIf {
            state.journey.context != null &&
                state.navigation.guiding &&
                !state.vehicleGps.blocksRouteDecisions &&
                !parkConflictConfirmed &&
                state.parkSpeedConflict != TripConflict.PENDING
        }
        val changes = listOfNotNull(
            evaluateEta(progress, state.navigation.progress),
            evaluateReserve(state, progress),
        )
        return Assessment(etaStatus, reserveStatus, changes)
    }

    private fun evaluateEta(
        progress: TripRouteProgress?,
        rawProgress: TripRouteProgress?,
    ): TripChange.EtaChanged? {
        if (progress == null) {
            etaBaseline = null
            etaCandidate = null
            etaStatus = EtaChangeStatus.HELD
            rawProgress?.let { lastEtaSample = maxOf(lastEtaSample, it.receivedAtElapsedMillis) }
            return null
        }
        val at = progress.receivedAtElapsedMillis
        if (at <= lastEtaSample) return null
        if (lastEtaSample != Long.MIN_VALUE && at - lastEtaSample > MAX_ETA_SAMPLE_GAP_MILLIS) {
            etaBaseline = null
            etaCandidate = null
        }
        lastEtaSample = at
        val baseline = etaBaseline ?: progress.also { etaBaseline = it }
        val deltaMillis = (at - baseline.receivedAtElapsedMillis) +
            (progress.remainingSeconds.toLong() - baseline.remainingSeconds) * 1_000
        etaStatus = EtaChangeStatus.MONITORING
        if (abs(deltaMillis) < ETA_CHANGE_MILLIS) {
            etaCandidate = null
            return null
        }
        val later = deltaMillis > 0
        val candidate = etaCandidate?.takeIf { it.later == later }
            ?: EtaCandidate(later, at).also { etaCandidate = it }
        etaStatus = EtaChangeStatus.CHANGE_PENDING
        if (at - candidate.since < ETA_CONFIRM_MILLIS ||
            lastEtaEvent?.let { at - it < ETA_MIN_REPEAT_MILLIS } == true
        ) {
            return null
        }
        lastEtaEvent = at
        etaBaseline = progress
        etaCandidate = null
        etaStatus = EtaChangeStatus.MONITORING
        return TripChange.EtaChanged(deltaMillis / 1_000, progress.estimatedArrivalUtcMillis)
    }

    private fun evaluateReserve(
        state: TripSnapshot,
        progress: TripRouteProgress?,
    ): TripChange.EnergyReserveChanged? {
        val margin = state.rangeMarginMeters
        val rangeAt = state.vehicle.rangeMeters.updatedAtMillis
        if (progress == null ||
            margin == null ||
            abs(rangeAt - progress.receivedAtElapsedMillis) > MAX_RANGE_AGE_MILLIS
        ) {
            reserveStatus = EnergyReserveStatus.HELD
            reserveCandidateSince = null
            return null
        }

        val progressAt = progress.receivedAtElapsedMillis
        if (rangeAt <= lastRangeAt && progressAt <= lastReserveProgressAt) return null
        val at = maxOf(rangeAt, progressAt)
        val previousAt = maxOf(lastRangeAt, lastReserveProgressAt)
        if (previousAt != Long.MIN_VALUE && at - previousAt > MAX_RANGE_AGE_MILLIS) {
            reserveCandidateSince = null
        }
        lastRangeAt = rangeAt
        lastReserveProgressAt = progressAt
        val crossesBoundary = if (lowReserve) {
            margin >= ENERGY_RECOVERY_METERS
        } else {
            margin <=
                ENERGY_LOW_METERS
        }
        if (!crossesBoundary) {
            reserveCandidateSince = null
            reserveStatus =
                if (lowReserve) EnergyReserveStatus.LOW else EnergyReserveStatus.SUFFICIENT
            return null
        }

        val since = reserveCandidateSince ?: at.also { reserveCandidateSince = it }
        if (at - since < ENERGY_CONFIRM_MILLIS) {
            reserveStatus = if (lowReserve) {
                EnergyReserveStatus.RECOVERY_PENDING
            } else {
                EnergyReserveStatus.LOW_PENDING
            }
            return null
        }
        lowReserve = !lowReserve
        reserveCandidateSince = null
        reserveStatus = if (lowReserve) EnergyReserveStatus.LOW else EnergyReserveStatus.SUFFICIENT
        return TripChange.EnergyReserveChanged(lowReserve, margin)
    }

    private fun resetRoute(route: Long?) {
        routeRevision = route
        etaBaseline = null
        lastEtaSample = Long.MIN_VALUE
        etaCandidate = null
        lastEtaEvent = null
        etaStatus = EtaChangeStatus.HELD
        lowReserve = false
        reserveCandidateSince = null
        lastRangeAt = Long.MIN_VALUE
        lastReserveProgressAt = Long.MIN_VALUE
        reserveStatus = EnergyReserveStatus.HELD
    }

    companion object {
        const val MAX_RANGE_AGE_MILLIS = 5_000L
        private const val ETA_CHANGE_MILLIS = 25_000L
        private const val ETA_CONFIRM_MILLIS = 3_000L
        private const val ETA_MIN_REPEAT_MILLIS = 30_000L
        private const val MAX_ETA_SAMPLE_GAP_MILLIS = 4_000L
        private const val ENERGY_LOW_METERS = 10_000
        private const val ENERGY_RECOVERY_METERS = 15_000
        private const val ENERGY_CONFIRM_MILLIS = 3_000L
    }
}
