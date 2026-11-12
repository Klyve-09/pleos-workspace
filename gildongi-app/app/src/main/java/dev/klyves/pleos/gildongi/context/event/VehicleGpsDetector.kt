package dev.klyves.pleos.gildongi.context.event

import dev.klyves.pleos.gildongi.context.model.TripConflict
import dev.klyves.pleos.gildongi.context.model.TripFix
import dev.klyves.pleos.gildongi.context.model.TripSignal
import dev.klyves.pleos.gildongi.context.model.TripSnapshot
import dev.klyves.pleos.gildongi.context.model.TripTime
import dev.klyves.pleos.gildongi.context.model.VehicleGpsComparison
import dev.klyves.pleos.gildongi.context.model.VehicleGpsMismatch
import dev.klyves.pleos.vehicle.SignalStatus
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** Compares motion only when the original fixes and a sustained vehicle reading overlap. */
internal class VehicleGpsDetector {
    private enum class Motion { STOPPED, MOVING }
    private data class Candidate(val mismatch: VehicleGpsMismatch?, val since: Long)

    private val fixes = ArrayDeque<TripFix>()
    private var motion: Motion? = null
    private var motionSince = 0L
    private var lastComparedUtc = 0L
    private var pending: Candidate? = null
    private var comparison = VehicleGpsComparison()

    fun evaluate(state: TripSnapshot, now: TripTime): VehicleGpsComparison {
        val speed = state.vehicle.speedMetersPerSecond
        val observedMotion = when {
            state.quality[TripSignal.SPEED] != SignalStatus.AVAILABLE ||
                state.parkSpeedConflict != TripConflict.CLEAR -> null
            speed.value == 0f -> Motion.STOPPED
            abs(speed.value ?: 0f) >= VEHICLE_MOVING_MPS -> Motion.MOVING
            else -> null
        }
        if (motion != observedMotion) {
            motion = observedMotion
            motionSince = now.elapsedMillis
            pending = null
            lastComparedUtc = 0
            hold()
        }

        val fix = state.location.wgs84
        if (observedMotion == null ||
            fix == null ||
            state.quality[TripSignal.LOCATION] != SignalStatus.AVAILABLE ||
            !fix.confidence.isFinite() ||
            !fix.isTimelyForComparison(now)
        ) {
            fixes.clear()
            return hold()
        }

        val previous = fixes.lastOrNull()
        if (previous == null || fix.sourceUtcMillis > previous.sourceUtcMillis) {
            if (previous != null &&
                fix.receivedAtElapsedMillis - previous.receivedAtElapsedMillis > MAX_FIX_GAP_MILLIS
            ) {
                fixes.clear()
                hold()
            }
            if (previous == null ||
                fixes.isEmpty() ||
                fix.receivedAtElapsedMillis - previous.receivedAtElapsedMillis >= MIN_SAMPLE_MILLIS
            ) {
                fixes.addLast(fix)
            }
        }

        val latest = fixes.last()
        if (abs(latest.receivedAtElapsedMillis - speed.updatedAtMillis) > MAX_SIGNAL_SKEW_MILLIS) {
            return hold()
        }
        while (latest.receivedAtElapsedMillis - fixes.first().receivedAtElapsedMillis >
            MAX_WINDOW_MILLIS
        ) {
            fixes.removeFirst()
        }
        val anchor = fixes.firstOrNull {
            it.receivedAtElapsedMillis >= motionSince &&
                latest.sourceUtcMillis - it.sourceUtcMillis in MIN_WINDOW_MILLIS..MAX_WINDOW_MILLIS
        } ?: return hold()
        val duration = latest.sourceUtcMillis - anchor.sourceUtcMillis
        val receiveDuration = latest.receivedAtElapsedMillis - anchor.receivedAtElapsedMillis
        if (abs(receiveDuration - duration) > MAX_SIGNAL_SKEW_MILLIS) return hold()
        if (latest.sourceUtcMillis == lastComparedUtc) return comparison
        lastComparedUtc = latest.sourceUtcMillis

        val gpsSpeed = distanceMeters(anchor, latest) * 1_000 / duration
        val gpsMotion = when {
            gpsSpeed <= GPS_STILL_MPS &&
                fixes.asSequence()
                    .dropWhile { it !== anchor }
                    .all { distanceMeters(anchor, it) <= GPS_STILL_MPS * duration / 1_000 } ->
                Motion.STOPPED
            gpsSpeed in GPS_MOVING_MPS..MAX_GPS_MPS -> Motion.MOVING
            else -> return hold(gpsSpeed)
        }
        val mismatch = when {
            observedMotion == gpsMotion -> null
            observedMotion == Motion.STOPPED -> VehicleGpsMismatch.GPS_MOVING_WHILE_STOPPED
            else -> VehicleGpsMismatch.GPS_STILL_WHILE_MOVING
        }
        return record(mismatch, gpsSpeed, latest.receivedAtElapsedMillis)
    }

    private fun record(
        mismatch: VehicleGpsMismatch?,
        gpsSpeed: Double,
        receivedAt: Long,
    ): VehicleGpsComparison {
        val confirmed = comparison.confirmedMismatch
        if (mismatch == confirmed) {
            pending = null
        } else {
            val candidate = pending?.takeIf { it.mismatch == mismatch }
                ?: Candidate(mismatch, receivedAt).also { pending = it }
            if (receivedAt - candidate.since < CONFIRM_MILLIS) {
                comparison =
                    VehicleGpsComparison(TripConflict.PENDING, mismatch, confirmed, gpsSpeed)
                return comparison
            }
            pending = null
        }
        val status = if (mismatch == null) TripConflict.CLEAR else TripConflict.ACTIVE
        comparison = VehicleGpsComparison(status, mismatch, mismatch, gpsSpeed)
        return comparison
    }

    private fun hold(gpsSpeed: Double? = null): VehicleGpsComparison {
        pending = null
        comparison = VehicleGpsComparison(
            confirmedMismatch = comparison.confirmedMismatch,
            gpsMetersPerSecond = gpsSpeed,
        )
        return comparison
    }

    private fun TripFix.isTimelyForComparison(now: TripTime): Boolean {
        val receiveAge = now.elapsedMillis - receivedAtElapsedMillis
        val lagAtReceipt = now.utcMillis - sourceUtcMillis - receiveAge
        return receiveAge in 0..MAX_FIX_GAP_MILLIS &&
            lagAtReceipt in -MAX_SIGNAL_SKEW_MILLIS..MAX_SIGNAL_SKEW_MILLIS
    }

    private fun distanceMeters(from: TripFix, to: TripFix): Double {
        val lat1 = Math.toRadians(from.latitude)
        val lat2 = Math.toRadians(to.latitude)
        val halfLatitude = sin((lat2 - lat1) / 2)
        val halfLongitude = sin(Math.toRadians(to.longitude - from.longitude) / 2)
        val chord =
            halfLatitude * halfLatitude + cos(lat1) * cos(lat2) * halfLongitude * halfLongitude
        return 12_742_000 * asin(sqrt(chord.coerceIn(0.0, 1.0)))
    }

    private companion object {
        const val MIN_SAMPLE_MILLIS = 200L
        const val MIN_WINDOW_MILLIS = 3_000L
        const val MAX_WINDOW_MILLIS = 5_000L
        const val MAX_FIX_GAP_MILLIS = 3_000L
        const val MAX_SIGNAL_SKEW_MILLIS = 1_500L
        const val CONFIRM_MILLIS = 2_000L
        const val VEHICLE_MOVING_MPS = 3f
        const val GPS_STILL_MPS = 0.75
        const val GPS_MOVING_MPS = 2.0
        const val MAX_GPS_MPS = 100.0
    }
}
