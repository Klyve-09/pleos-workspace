package dev.klyves.pleos.gildongi.context.engine

import dev.klyves.pleos.gildongi.context.event.EventDetectionEngine
import dev.klyves.pleos.gildongi.context.event.RouteEventDetector
import dev.klyves.pleos.gildongi.context.event.TripChange
import dev.klyves.pleos.gildongi.context.event.TripEvent
import dev.klyves.pleos.gildongi.context.event.VehicleGpsDetector
import dev.klyves.pleos.gildongi.context.model.LOCATION_MAX_AGE_MILLIS
import dev.klyves.pleos.gildongi.context.model.TripConflict
import dev.klyves.pleos.gildongi.context.model.TripInput
import dev.klyves.pleos.gildongi.context.model.TripJourney
import dev.klyves.pleos.gildongi.context.model.TripMotion
import dev.klyves.pleos.gildongi.context.model.TripNavigation
import dev.klyves.pleos.gildongi.context.model.TripSignal
import dev.klyves.pleos.gildongi.context.model.TripSnapshot
import dev.klyves.pleos.gildongi.context.model.TripTime
import dev.klyves.pleos.vehicle.SignalStatus
import dev.klyves.pleos.vehicle.VEHICLE_SPEED_MAX_AGE_MILLIS
import dev.klyves.pleos.vehicle.VehicleGear
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The foreground owner submits inputs on a single thread. Events are evaluated before publication,
 * so a StateFlow observer may skip a snapshot and still recover the corresponding events.
 */
internal class TripContextEngine(entry: TripJourney) {
    data class State(
        val snapshot: TripSnapshot,
        val recentEvents: List<TripEvent> = emptyList(),
        val discardedThrough: Long = 0,
    )

    private val mutableState = MutableStateFlow(State(TripSnapshot(entry)))
    val state = mutableState.asStateFlow()
    private var eventSequence = 0L
    private var routeFloor = 0L
    private var conflictSince: Long? = null
    private var conflictConfirmed = false
    private var vehicleGpsDetector = VehicleGpsDetector()
    private var routeEventDetector = RouteEventDetector()
    private var drivingTime = ObservedDrivingTime()

    fun start(entry: TripJourney, now: TripTime): Long {
        val previous = state.value.snapshot
        if (previous.collecting) return previous.session
        drivingTime = ObservedDrivingTime()
        val session = previous.session + 1
        val next = TripSnapshot(entry, session, previous.revision + 1, collecting = true)
        val discardedThrough = eventSequence
        val events = EventDetectionEngine.changes(previous, next, null).map {
            event(next, now, next.navigation.routeRevision, it)
        }
        mutableState.value = State(next, events, discardedThrough)
        return session
    }

    fun stop(session: Long) {
        val current = state.value
        val previous = current.snapshot
        if (session != previous.session || !previous.collecting) return
        clearConflict()
        vehicleGpsDetector = VehicleGpsDetector()
        routeEventDetector = RouteEventDetector()
        mutableState.value = current.copy(
            snapshot = TripSnapshot(previous.journey, session, previous.revision + 1),
        )
    }

    fun submit(session: Long, input: TripInput, now: TripTime) {
        val current = state.value
        val before = current.snapshot
        if (session != before.session || !before.collecting) return
        val journeyChanged =
            input is TripInput.Entry && input.value.context != before.journey.context
        if (journeyChanged) drivingTime = ObservedDrivingTime()
        if (input is TripInput.Vehicle) {
            drivingTime.observe(
                input.value.speedMetersPerSecond,
                now.elapsedMillis,
            )
        }
        val candidate = when (input) {
            is TripInput.Entry -> if (journeyChanged) {
                routeFloor = maxOf(routeFloor, before.navigation.routeRevision ?: 0)
                before.copy(
                    journey = input.value,
                    navigation = TripNavigation(status = before.navigation.status),
                )
            } else {
                before.copy(journey = input.value)
            }
            is TripInput.Vehicle -> before.copy(vehicle = input.value)
            is TripInput.Location -> before.copy(location = input.value)
            is TripInput.Navigation -> {
                val route = input.value.routeRevision
                if (route != null &&
                    (route <= routeFloor || route < (before.navigation.routeRevision ?: 0))
                ) {
                    return
                }
                if (route ==
                    null
                ) {
                    routeFloor = maxOf(routeFloor, before.navigation.routeRevision ?: 0)
                }
                val previousProgress = before.navigation.progress
                val incoming = input.value.progress?.takeIf { it.routeRevision == route }
                val progress = if (incoming != null &&
                    previousProgress != null &&
                    previousProgress.routeRevision == route &&
                    incoming.receivedAtElapsedMillis < previousProgress.receivedAtElapsedMillis
                ) {
                    previousProgress
                } else {
                    incoming
                }
                before.copy(navigation = input.value.copy(progress = progress))
            }
            TripInput.Tick -> before
        }
        val wasConflictConfirmed = conflictConfirmed
        val sourceState = evaluate(candidate.copy(observedDrivingMillis = drivingTime.millis), now)
        val compared = sourceState.copy(vehicleGps = vehicleGpsDetector.evaluate(sourceState, now))
        val routeAssessment = routeEventDetector.evaluate(compared, conflictConfirmed)
        val evaluated = compared.copy(
            etaChangeStatus = routeAssessment.eta,
            energyReserveStatus = routeAssessment.energy,
        )
        if (evaluated == before) return
        val after = evaluated.copy(revision = before.revision + 1)
        val eventBaseline = if (journeyChanged) {
            before.copy(
                navigation = TripNavigation(),
                quality = before.quality + after.quality.filterKeys {
                    it == TripSignal.NAVIGATION || it == TripSignal.ROUTE_PROGRESS
                },
            )
        } else {
            before
        }
        val conflictChanged = conflictConfirmed.takeIf { it != wasConflictConfirmed }
        val detected = EventDetectionEngine.changes(eventBaseline, after, conflictChanged) +
            routeAssessment.changes
        val changes = detected.map {
            event(
                after,
                now,
                after.navigation.routeRevision ?: eventBaseline.navigation.routeRevision,
                it,
            )
        }
        val retained = (if (journeyChanged) emptyList() else current.recentEvents) + changes
        val recent = retained.takeLast(EVENT_CAPACITY)
        mutableState.value = State(
            after,
            recent,
            recent.firstOrNull()?.let { it.sequence - 1 } ?: eventSequence,
        )
    }

    private fun event(
        state: TripSnapshot,
        time: TripTime,
        routeRevision: Long?,
        change: TripChange,
    ) = TripEvent(
        ++eventSequence,
        state.session,
        state.revision,
        state.journey.id,
        state.journey.revision,
        routeRevision,
        time.elapsedMillis,
        change,
    )

    private fun evaluate(state: TripSnapshot, now: TripTime): TripSnapshot {
        val vehicle = state.vehicle
        val speed = vehicle.speedMetersPerSecond
        val range = vehicle.rangeMeters
        val rangeStatus = if (range.status == SignalStatus.AVAILABLE &&
            now.elapsedMillis - range.updatedAtMillis !in 0..RouteEventDetector.MAX_RANGE_AGE_MILLIS
        ) {
            SignalStatus.STALE
        } else {
            range.status
        }
        val speedStatus = if (speed.status == SignalStatus.AVAILABLE &&
            now.elapsedMillis - speed.updatedAtMillis !in 0..VEHICLE_SPEED_MAX_AGE_MILLIS
        ) {
            SignalStatus.STALE
        } else {
            speed.status
        }
        val locationStatus = when {
            state.location.status != SignalStatus.AVAILABLE -> state.location.status
            state.location.wgs84?.isFresh(now) == true -> SignalStatus.AVAILABLE
            else -> SignalStatus.STALE
        }
        val navigation = state.navigation
        val progress = navigation.progress
        val progressStatus = when {
            progress == null ||
                progress.routeRevision != navigation.routeRevision ||
                progress.remainingMeters < 0 ||
                progress.remainingSeconds < 0 -> SignalStatus.UNAVAILABLE
            locationStatus != SignalStatus.AVAILABLE -> SignalStatus.STALE
            now.elapsedMillis - progress.receivedAtElapsedMillis !in 0..LOCATION_MAX_AGE_MILLIS ->
                SignalStatus.STALE
            else -> SignalStatus.AVAILABLE
        }

        val metersPerSecond = speed.value?.takeIf { speedStatus == SignalStatus.AVAILABLE }
        val gear = vehicle.gear.value?.takeIf { vehicle.gear.status == SignalStatus.AVAILABLE }
        val conflict = when {
            metersPerSecond == null || gear == null -> {
                conflictSince = null
                TripConflict.UNKNOWN
            }
            gear == VehicleGear.PARK && metersPerSecond != 0f -> {
                val since = conflictSince ?: now.elapsedMillis.also { conflictSince = it }
                if (speed.updatedAtMillis - since >=
                    PARK_SPEED_CONFIRM_MILLIS
                ) {
                    conflictConfirmed = true
                }
                if (conflictConfirmed) TripConflict.ACTIVE else TripConflict.PENDING
            }
            else -> {
                clearConflict()
                TripConflict.CLEAR
            }
        }
        val motion = when {
            metersPerSecond == null || gear == null -> TripMotion.UNKNOWN
            conflict != TripConflict.CLEAR -> TripMotion.UNKNOWN
            metersPerSecond != 0f -> TripMotion.MOVING
            gear == VehicleGear.PARK -> TripMotion.PARKED
            gear == VehicleGear.DRIVE -> TripMotion.SIGNAL_WAIT
            else -> TripMotion.OTHER_STOPPED
        }
        return state.copy(
            quality = mapOf(
                TripSignal.SPEED to speedStatus,
                TripSignal.GEAR to vehicle.gear.status,
                TripSignal.RANGE to rangeStatus,
                TripSignal.UX_RESTRICTIONS to vehicle.uxRestrictions.status,
                TripSignal.BATTERY to vehicle.batteryPercent.status,
                TripSignal.FUEL to vehicle.fuelPercent.status,
                TripSignal.LOCATION to locationStatus,
                TripSignal.NAVIGATION to navigation.status,
                TripSignal.ROUTE_PROGRESS to progressStatus,
            ),
            parkSpeedConflict = conflict,
            motion = motion,
        )
    }

    private fun clearConflict() {
        conflictSince = null
        conflictConfirmed = false
    }

    private companion object {
        const val PARK_SPEED_CONFIRM_MILLIS = 1_000L
        const val EVENT_CAPACITY = 64
    }
}
