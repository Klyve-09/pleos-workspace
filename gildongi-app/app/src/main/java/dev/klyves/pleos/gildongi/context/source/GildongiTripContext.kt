package dev.klyves.pleos.gildongi.context.source

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import dev.klyves.pleos.gildongi.context.engine.TripContextEngine
import dev.klyves.pleos.gildongi.context.journey.JourneyEntryState
import dev.klyves.pleos.gildongi.context.model.GuidanceEnd
import dev.klyves.pleos.gildongi.context.model.TripDestination
import dev.klyves.pleos.gildongi.context.model.TripFix
import dev.klyves.pleos.gildongi.context.model.TripInput
import dev.klyves.pleos.gildongi.context.model.TripJourney
import dev.klyves.pleos.gildongi.context.model.TripLocation
import dev.klyves.pleos.gildongi.context.model.TripMatchedPosition
import dev.klyves.pleos.gildongi.context.model.TripNavigation
import dev.klyves.pleos.gildongi.context.model.TripRouteProgress
import dev.klyves.pleos.gildongi.context.model.TripTime
import dev.klyves.pleos.kakaonavi.NavigationState
import dev.klyves.pleos.location.LocationState
import dev.klyves.pleos.vehicle.SignalStatus
import dev.klyves.pleos.vehicle.VehicleSnapshot

/** Receives observations from the existing foreground owners without making SDK subscriptions. */
internal class GildongiTripContext(private val entry: () -> JourneyEntryState) {
    private val engine = TripContextEngine(TripJourney.from(entry()))
    val state = engine.state
    private val handler = Handler(Looper.getMainLooper())
    private var session: Long? = null
    private val tick = object : Runnable {
        override fun run() {
            if (session == null) return
            submit(TripInput.Tick)
            handler.postDelayed(this, 500)
        }
    }

    fun start() {
        if (session != null) return
        session = engine.start(TripJourney.from(entry()), now())
        handler.postDelayed(tick, 500)
    }

    fun stop() {
        session?.let(engine::stop)
        session = null
        handler.removeCallbacks(tick)
    }

    fun syncEntry() {
        val token = session ?: return
        engine.submit(token, TripInput.Entry(TripJourney.from(entry())), now())
    }

    fun onVehicle(snapshot: VehicleSnapshot) = submit(TripInput.Vehicle(snapshot))

    fun onLocation(state: LocationState) {
        val status = when (state.phase) {
            LocationState.Phase.IDLE, LocationState.Phase.WAITING -> SignalStatus.WAITING
            LocationState.Phase.AVAILABLE -> SignalStatus.AVAILABLE
            LocationState.Phase.STALE -> SignalStatus.STALE
            LocationState.Phase.UNSUPPORTED -> SignalStatus.UNSUPPORTED
            LocationState.Phase.PERMISSION_REQUIRED -> SignalStatus.PERMISSION_REQUIRED
            LocationState.Phase.ERROR -> SignalStatus.ERROR
        }
        submit(
            TripInput.Location(
                TripLocation(
                    status,
                    state.fix?.let {
                        TripFix(
                            it.latitude,
                            it.longitude,
                            it.altitude,
                            it.heading,
                            it.confidence,
                            it.timestampMillis,
                            state.receivedAtElapsedMillis,
                        )
                    },
                ),
            ),
        )
    }

    fun onNavigation(state: NavigationState, hasLocationPermission: Boolean) {
        val status = when {
            !hasLocationPermission -> SignalStatus.PERMISSION_REQUIRED
            state.phase == NavigationState.Phase.STOPPED -> SignalStatus.UNAVAILABLE
            state.phase == NavigationState.Phase.NOT_CONFIGURED -> SignalStatus.UNSUPPORTED
            state.phase == NavigationState.Phase.STARTING -> SignalStatus.WAITING
            state.phase == NavigationState.Phase.ERROR -> SignalStatus.ERROR
            else -> SignalStatus.AVAILABLE
        }
        val routeUpdatedAt = state.routeUpdatedAtElapsedMillis.takeIf { it > 0 }
        submit(
            TripInput.Navigation(
                TripNavigation(
                    status = status,
                    routeRevision = state.routeRevision.takeIf { routeUpdatedAt != null },
                    routeUpdatedAtElapsedMillis = routeUpdatedAt,
                    destination = state.destination?.let {
                        TripDestination(it.name, it.latitude, it.longitude)
                    },
                    guiding = state.guidanceStarted,
                    guidanceEnd = state.guidanceEnd
                        ?.takeUnless { it == NavigationState.GuidanceEnd.JOURNEY_CHANGED }
                        ?.let { GuidanceEnd.valueOf(it.name) },
                    progress = state.progress?.let {
                        TripRouteProgress(
                            it.routeRevision,
                            it.remainingMeters,
                            it.remainingSeconds,
                            it.calculatedAtUtcMillis,
                            it.receivedAtElapsedMillis,
                        )
                    },
                    matched = state.matchedPosition?.let {
                        TripMatchedPosition(
                            it.x,
                            it.y,
                            it.timestampUtcMillis.takeIf { time -> time > 0 },
                            it.receivedAtElapsedMillis,
                            state.roadName.takeIf(String::isNotBlank),
                        )
                    },
                ),
            ),
        )
    }

    private fun submit(input: TripInput) {
        val token = session ?: return
        val time = now()
        val journey = TripJourney.from(entry())
        if (state.value.snapshot.journey != journey) {
            engine.submit(token, TripInput.Entry(journey), time)
        }
        engine.submit(token, input, time)
    }

    private fun now() = TripTime(SystemClock.elapsedRealtime(), System.currentTimeMillis())
}
