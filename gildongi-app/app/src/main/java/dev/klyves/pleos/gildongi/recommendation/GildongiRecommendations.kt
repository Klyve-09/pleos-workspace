package dev.klyves.pleos.gildongi.recommendation

import android.content.Context
import android.os.SystemClock
import androidx.compose.runtime.staticCompositionLocalOf
import dev.klyves.pleos.gildongi.journey.JourneyEntryPhase
import dev.klyves.pleos.gildongi.journey.TripMotion
import dev.klyves.pleos.gildongi.journey.TripSignal
import dev.klyves.pleos.gildongi.journey.TripSnapshot
import dev.klyves.pleos.gildongi.journey.TripTime
import dev.klyves.pleos.vehicle.SignalStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import timber.log.Timber

internal val LocalGildongiRecommendations =
    staticCompositionLocalOf<GildongiRecommendations?> { null }

internal val LocalReadRecommendation = staticCompositionLocalOf<(Long) -> Unit> { {} }

internal class GildongiRecommendations(
    private val context: Context,
    private val scope: CoroutineScope,
    private val snapshot: () -> TripSnapshot,
    private val isParked: () -> Boolean,
    private val sdkReady: () -> Boolean,
) {
    private data class Request(
        val id: Long,
        val journey: String,
        val revision: Long,
        val session: Long,
        val route: Long?,
        val origin: PlacePoint,
        val destination: PlacePoint?,
    )

    private val mutableState = MutableStateFlow(RecommendationResult(RecommendationStatus.IDLE))
    val state = mutableState.asStateFlow()
    private val places = KakaoRecommendationPlaces()
    private var nextId = 0L
    private var request: Request? = null
    private var job: Job? = null

    fun search(kind: PlaceRequest, expectedRevision: Long) {
        val current = snapshot()
        val journey = current.journey.id ?: return
        if (!canInteract(current) ||
            current.journey.revision != expectedRevision ||
            job?.isActive == true
        ) {
            return
        }
        request = null
        val origin = current.origin() ?: return show(RecommendationStatus.NEEDS_LOCATION)
        if (!sdkReady()) return show(RecommendationStatus.NEEDS_MAP)
        val destination = if (kind.commute) {
            current.commuteDestination() ?: return show(RecommendationStatus.NEEDS_ROUTE)
        } else {
            null
        }
        val started = Request(
            ++nextId,
            journey,
            expectedRevision,
            current.session,
            current.navigation.routeRevision,
            origin,
            destination,
        )
        request = started
        show(RecommendationStatus.SEARCHING)
        job = scope.launch {
            val startTime = SystemClock.elapsedRealtime()
            val result = try {
                val models = RecommendationModels.load(context)
                if (models == null || (kind == PlaceRequest.SHORT_BREAK && !models.hasClaude)) {
                    RecommendationResult(RecommendationStatus.NEEDS_KEY)
                } else {
                    RecommendationEngine(
                        places,
                        models::select,
                        models::selectBreakLookup,
                        SystemClock::elapsedRealtime,
                    ).recommend(kind, origin, destination)
                }
            } catch (error: RecommendationProviderError) {
                Timber.tag(
                    "GildongiRecommendation",
                ).i("provider=%s code=%s", error.provider, error.code)
                val status = if (error.code in listOf(401, 403)) {
                    RecommendationStatus.NEEDS_KEY
                } else {
                    RecommendationStatus.UNAVAILABLE
                }
                RecommendationResult(status)
            }
            if (request == started && isCurrent(started, snapshot())) {
                mutableState.value = result.copy(requestId = started.id)
                Timber.tag("GildongiRecommendation").i(
                    "request=%d status=%s totalMs=%d",
                    started.id,
                    result.status,
                    SystemClock.elapsedRealtime() - startTime,
                )
            } else if (request == started) {
                clear()
            }
        }
    }

    fun onTripUpdated(current: TripSnapshot) {
        val started = request ?: return
        if (!isCurrent(started, current) || isExpired()) {
            Timber.tag("GildongiRecommendation").i(
                "invalidated motion=%s gps=%s fix=%s sdkReady=%s routeChanged=%s",
                current.motion,
                current.vehicleGps.status,
                current.quality[TripSignal.LOCATION],
                sdkReady(),
                started.route != current.navigation.routeRevision,
            )
            clear()
        }
    }

    fun placeToRead(requestId: Long): VerifiedPlace? {
        val result = state.value
        val started =
            request?.takeIf { it.id == requestId && result.requestId == requestId } ?: return null
        return result.selected?.takeIf { isCurrent(started, snapshot()) && !isExpired() }
    }

    fun clear() {
        request = null
        job?.cancel()
        job = null
        show(RecommendationStatus.IDLE)
    }

    private fun show(status: RecommendationStatus) {
        mutableState.value = RecommendationResult(status)
    }

    private fun isExpired(): Boolean = state.value.selected != null &&
        SystemClock.elapsedRealtime() - state.value.lookedUpAt >= 60_000

    private fun isCurrent(started: Request, current: TripSnapshot): Boolean =
        canInteract(current) &&
            sdkReady() &&
            started.journey == current.journey.id &&
            started.revision == current.journey.revision &&
            started.session == current.session &&
            started.route == current.navigation.routeRevision &&
            (current.origin()?.distanceTo(started.origin) ?: Float.POSITIVE_INFINITY) <= 100 &&
            (started.destination == null || current.commuteDestination() == started.destination)

    private fun canInteract(current: TripSnapshot): Boolean = isParked() &&
        current.collecting &&
        current.motion == TripMotion.PARKED &&
        current.journey.phase == JourneyEntryPhase.ACTIVE

    private fun TripSnapshot.origin(): PlacePoint? = location.wgs84?.takeIf {
        quality[TripSignal.LOCATION] == SignalStatus.AVAILABLE &&
            !vehicleGps.blocksRouteDecisions &&
            it.isFresh(TripTime(SystemClock.elapsedRealtime(), System.currentTimeMillis()))
    }?.let { PlacePoint(it.latitude, it.longitude) }

    private fun TripSnapshot.commuteDestination(): PlacePoint? {
        if (!navigation.guiding || (routeProgress?.remainingSeconds ?: 0) <= 0) return null
        return navigation.destination?.let {
            PlacePoint(it.latitude, it.longitude)
        }?.takeIf { it.isValid }
    }
}
