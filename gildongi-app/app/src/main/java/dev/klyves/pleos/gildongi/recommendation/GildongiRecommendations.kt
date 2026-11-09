package dev.klyves.pleos.gildongi.recommendation

import android.content.Context
import android.os.SystemClock
import androidx.compose.runtime.staticCompositionLocalOf
import dev.klyves.pleos.gildongi.data.pleos.GildongiNavigation
import dev.klyves.pleos.gildongi.journey.JourneyEntryPhase
import dev.klyves.pleos.gildongi.journey.TripMotion
import dev.klyves.pleos.gildongi.journey.TripSignal
import dev.klyves.pleos.gildongi.journey.TripSnapshot
import dev.klyves.pleos.gildongi.journey.TripTime
import dev.klyves.pleos.gildongi.vehicle.VehiclePresentation
import dev.klyves.pleos.kakaonavi.MapMarker
import dev.klyves.pleos.kakaonavi.NavigationDestination
import dev.klyves.pleos.kakaonavi.NavigationState
import dev.klyves.pleos.vehicle.SignalStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import timber.log.Timber

internal val LocalGildongiRecommendations =
    staticCompositionLocalOf<GildongiRecommendations?> { null }

internal class GildongiRecommendations(
    private val context: Context,
    private val scope: CoroutineScope,
    private val memory: RecommendationMemory,
    private val snapshot: () -> TripSnapshot,
    private val isParked: () -> Boolean,
    private val navigation: GildongiNavigation,
    private val speechAllowed: () -> Boolean,
    private val onRead: (RecommendationCardEntry) -> Unit,
    private val onOutputChanged: () -> Unit,
) {
    private data class Request(
        val id: Long,
        val session: CardSession,
        val origin: PlacePoint,
        val destination: PlacePoint?,
    )

    private val mutableState = MutableStateFlow(RecommendationOutput())
    val state = mutableState.asStateFlow()
    private val places = KakaoRecommendationPlaces()
    private val cards = mutableListOf<RecommendationCardEntry>()
    private var shownId: Long? = null
    private var confirmation: DestinationConfirmation? = null
    private var request: Request? = null
    private var job: Job? = null
    private var expiry: Job? = null
    private var status = RecommendationStatus.IDLE
    private var presentation = VehiclePresentation.UNKNOWN
    private val mapState get() = navigation.state.value.navigation
    private val sdkReady get() = mapState.mapReady &&
        (
            mapState.phase == NavigationState.Phase.READY ||
                mapState.phase == NavigationState.Phase.GUIDING
            )

    init {
        navigation.navigator.setMarkerListener(::selectMarker)
    }

    fun search(kind: PlaceRequest, expectedRevision: Long) {
        val current = snapshot()
        val session = CardSession.from(current) ?: return
        if (!canInteract(current) || session.revision != expectedRevision || request != null) return
        val origin = current.origin() ?: return show(RecommendationStatus.NEEDS_LOCATION)
        if (!sdkReady) return show(RecommendationStatus.NEEDS_MAP)
        val destination = if (kind.commute) {
            current.commuteDestination() ?: return show(RecommendationStatus.NEEDS_ROUTE)
        } else {
            null
        }
        val started = Request(++memory.sequence, session, origin, destination)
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
                val failure = if (error.code in listOf(401, 403)) {
                    RecommendationStatus.NEEDS_KEY
                } else {
                    RecommendationStatus.UNAVAILABLE
                }
                RecommendationResult(failure)
            }
            if (request != started) return@launch
            request = null
            job = null
            if (!isCurrent(started, snapshot())) {
                show(RecommendationStatus.IDLE)
                return@launch
            }
            val place = result.selected
            val category = result.category
            if (place != null &&
                category != null &&
                result.lookedUpAt + PLACE_TTL > SystemClock.elapsedRealtime()
            ) {
                add(
                    RecommendationCardEntry(
                        started.id,
                        started.session,
                        RecommendationCard.Place(place, category),
                        result.lookedUpAt + PLACE_TTL,
                        started.origin,
                        started.destination,
                    ),
                    showNow = isParked(),
                )
            } else {
                show(result.status)
            }
            Timber.tag("GildongiRecommendation").i(
                "request=%d status=%s totalMs=%d",
                started.id,
                result.status,
                SystemClock.elapsedRealtime() - startTime,
            )
        }
    }

    fun showSummary(expectedRevision: Long) {
        val current = snapshot()
        val session = CardSession.from(current) ?: return
        if (!canInteract(current) || session.revision != expectedRevision || request != null) return
        val summary = current.summary() ?: return
        add(
            RecommendationCardEntry(
                ++memory.sequence,
                session,
                summary,
                SystemClock.elapsedRealtime() + SUMMARY_TTL,
            ),
        )
    }

    fun showChecklist(expectedRevision: Long) {
        val current = snapshot()
        val session = CardSession.from(current) ?: return
        if (!canInteract(current) ||
            session.revision != expectedRevision ||
            memory.saved.isEmpty() ||
            request != null
        ) {
            return
        }
        val names = memory.saved.values.toList().takeLast(5).map { it.name }
        add(
            RecommendationCardEntry(
                ++memory.sequence,
                session,
                RecommendationCard.Checklist(names),
                SystemClock.elapsedRealtime() + PLACE_TTL,
            ),
        )
    }

    fun act(action: RecommendationAction, id: Long, revision: Long) {
        val current = snapshot()
        onTripUpdated(current)
        val output = state.value
        val entry = output.current ?: return
        if (output.actionRevision != revision || entry.id != id || !canInteract(current)) return
        when (action) {
            RecommendationAction.NEXT -> {
                if (cards.size < 2) return
                shownId = cards[output.position % cards.size].id
                publish(current)
            }
            RecommendationAction.SAVE -> {
                val place = (entry.card as? RecommendationCard.Place)?.place?.place ?: return
                memory.save(place, System.currentTimeMillis())
                publish(current)
            }
            RecommendationAction.SHOW_ON_MAP -> {
                if (output.canShowOnMap) {
                    entry.mappablePlace()?.providerId?.let(
                        navigation::showMarker,
                    )
                }
            }
            RecommendationAction.SELECT -> openConfirmation(current, entry)
            RecommendationAction.READ -> {
                if (entry.card !is RecommendationCard.Checklist && speechAllowed()) onRead(entry)
            }
        }
    }

    private fun selectMarker(id: String, mapGeneration: Int) {
        val current = snapshot()
        onTripUpdated(current)
        if (!canInteract(current) ||
            !mapState.mapReady ||
            mapGeneration != mapState.mapGeneration
        ) {
            return
        }
        if (state.value.current?.mappablePlace()?.providerId == id) return
        val entry = cards.lastOrNull { it.mappablePlace()?.providerId == id } ?: return
        shownId = entry.id
        publish(current)
    }

    private fun openConfirmation(current: TripSnapshot, entry: RecommendationCardEntry) {
        if (!state.value.canConfirmDestination || confirmation != null) return
        val place = entry.mappablePlace() ?: return
        confirmation = DestinationConfirmation(
            ++memory.sequence,
            entry,
            NavigationDestination(
                place.name.take(100),
                place.approach.latitude,
                place.approach.longitude,
            ),
            place.address,
            mapState.destination,
            mapState.routeRevision,
            mapState.mapGeneration,
            navigation.state.value.journeyGeneration,
        )
        publish(current)
    }

    fun dismissConfirmation(id: Long) {
        if (confirmation?.id != id) return
        confirmation = null
        onTripUpdated(snapshot())
    }

    fun confirmDestination(id: Long) {
        val current = snapshot()
        onTripUpdated(current)
        val target = confirmation?.takeIf { it.id == id } ?: return
        confirmation = null
        publish(current)
        navigation.navigate(target.destination, target.journeyGeneration) {
            val latest = snapshot()
            // Replacing a destination clears the previous route as part of this request.
            val session = CardSession.from(latest)?.copy(route = target.entry.session.route)
            canInteract(latest) &&
                session == target.entry.session &&
                mapState.mapGeneration == target.mapGeneration &&
                mapState.routeRevision == target.routeRevision &&
                isCurrentPlace(target.entry, latest) &&
                SystemClock.elapsedRealtime() < target.entry.expiresAt
        }
    }

    fun onPresentation(value: VehiclePresentation) {
        if (presentation == value) return
        presentation = value
        onTripUpdated(snapshot(), invalidateActions = true)
    }

    fun onTripUpdated(current: TripSnapshot, invalidateActions: Boolean = false) {
        request?.let {
            if (!isCurrent(it, current)) {
                request = null
                job?.cancel()
                job = null
                status = RecommendationStatus.IDLE
            }
        }
        restore(current)
        val lostCards = cards.removeAll { !isCurrent(it, current) }
        if (lostCards) scheduleExpiry()
        if (cards.none { it.id == shownId }) shownId = cards.lastOrNull()?.id
        if (cards.isEmpty() && lostCards && status == RecommendationStatus.SELECTED) {
            status = RecommendationStatus.EXPIRED
        }
        publish(current, invalidateActions)
    }

    fun canContinueSpeech(id: Long): Boolean {
        val entry = cards.firstOrNull { it.id == id } ?: return false
        return shownId == id && isCurrent(entry, snapshot())
    }

    fun clear(keepForRecreation: Boolean = false) {
        if (keepForRecreation) {
            val current = snapshot()
            memory.cardsForRecreation =
                cards.filter { isCurrent(it, current) && it.session.route == null }
            memory.currentId = shownId
        } else {
            memory.cardsForRecreation = emptyList()
            memory.currentId = null
        }
        request = null
        job?.cancel()
        job = null
        expiry?.cancel()
        expiry = null
        cards.clear()
        shownId = null
        confirmation = null
        show(RecommendationStatus.IDLE)
    }

    private fun restore(current: TripSnapshot) {
        if (memory.cardsForRecreation.isEmpty() || !canInteract(current)) return
        val session = CardSession.from(current) ?: return
        if (memory.cardsForRecreation.any { it.origin != null } && current.origin() == null) return
        val restored = memory.cardsForRecreation
            .filter {
                it.session.journey == session.journey &&
                    it.session.revision == session.revision &&
                    it.session.route == session.route
            }
            .map { it.copy(session = session) }.filter { isCurrent(it, current) }
        cards.addAll(restored)
        shownId = memory.currentId?.takeIf { id -> restored.any { it.id == id } }
            ?: restored.lastOrNull()?.id
        memory.cardsForRecreation = emptyList()
        memory.currentId = null
        if (restored.isNotEmpty()) {
            status = RecommendationStatus.SELECTED
            scheduleExpiry()
        }
    }

    private fun add(entry: RecommendationCardEntry, showNow: Boolean = true) {
        val new = entry.card
        cards.removeAll {
            val old = it.card
            if (old is RecommendationCard.Place && new is RecommendationCard.Place) {
                old.place.place.id == new.place.place.id
            } else {
                old::class == new::class
            }
        }
        if (cards.size >= 4) cards.removeAt(0)
        cards += entry
        if (showNow || cards.none { it.id == shownId }) shownId = entry.id
        scheduleExpiry()
        show(RecommendationStatus.SELECTED)
    }

    private fun scheduleExpiry() {
        expiry?.cancel()
        expiry = cards.minOfOrNull { it.expiresAt }?.let { deadline ->
            scope.launch {
                delay((deadline - SystemClock.elapsedRealtime()).coerceAtLeast(0))
                onTripUpdated(snapshot())
            }
        }
    }

    private fun show(value: RecommendationStatus) {
        status = value
        publish(snapshot())
    }

    private fun publish(current: TripSnapshot, invalidateActions: Boolean = false) {
        val previous = state.value
        val index = cards.indexOfFirst { it.id == shownId }
        val entry = cards.getOrNull(index)
        val place = (entry?.card as? RecommendationCard.Place)?.place?.place
        val parked = canInteract(current)
        val selected = entry?.mappablePlace()
        val canConfirm = parked &&
            selected != null &&
            navigation.canNavigate() &&
            mapState.phase != NavigationState.Phase.ROUTING
        confirmation = confirmation?.takeIf {
            canConfirm &&
                it.entry.id == entry?.id &&
                it.mapGeneration == mapState.mapGeneration &&
                it.previousDestination === mapState.destination &&
                it.routeRevision == mapState.routeRevision &&
                it.journeyGeneration == navigation.state.value.journeyGeneration
        }
        val next = RecommendationOutput(
            status = status,
            current = entry,
            position = index + 1,
            count = cards.size,
            saved = place != null && memory.saved.containsKey(place.id),
            selected = parked && selected != null && mapState.mapReady && !mapState.markerError,
            canShowOnMap = parked &&
                selected != null &&
                navigation.canNavigate() &&
                !mapState.markerError,
            canConfirmDestination = canConfirm,
            confirmation = confirmation,
            hasChecklist = memory.saved.isNotEmpty(),
            hasSummary = current.summary() != null,
            canRead = entry != null && speechAllowed(),
            actionRevision = previous.actionRevision,
        )
        if (next != previous || invalidateActions) {
            mutableState.value = next.copy(actionRevision = previous.actionRevision + 1)
            onOutputChanged()
        }
        val markers = if (parked) {
            cards.mapNotNull { card ->
                card.mappablePlace()?.let {
                    MapMarker(
                        requireNotNull(it.providerId),
                        it.name,
                        it.point.latitude,
                        it.point.longitude,
                        card.id,
                    )
                }
            }.distinctBy { it.id }
        } else {
            emptyList()
        }
        navigation.navigator.setMarkers(markers, selected?.providerId)
    }

    private fun isCurrent(request: Request, trip: TripSnapshot): Boolean =
        hasCurrentSession(request.session, trip) &&
            sdkReady &&
            (trip.origin()?.distanceTo(request.origin) ?: Float.POSITIVE_INFINITY) <= 100 &&
            (request.destination == null || trip.commuteDestination() == request.destination)

    private fun isCurrent(entry: RecommendationCardEntry, trip: TripSnapshot): Boolean {
        if (SystemClock.elapsedRealtime() >= entry.expiresAt ||
            !hasCurrentSession(entry.session, trip)
        ) {
            return false
        }
        return when (entry.card) {
            is RecommendationCard.Place -> isCurrentPlace(entry, trip) &&
                (entry.destination == null || trip.commuteDestination() == entry.destination)
            is RecommendationCard.Summary -> trip.summary()?.let { fresh ->
                entry.card.rangeMeters == null || fresh.rangeMeters != null
            } == true
            is RecommendationCard.Checklist -> true
        }
    }

    private fun isCurrentPlace(entry: RecommendationCardEntry, trip: TripSnapshot): Boolean =
        entry.origin?.let {
            (trip.origin()?.distanceTo(it) ?: Float.POSITIVE_INFINITY) <= 100
        } == true

    private fun RecommendationCardEntry.mappablePlace(): RecommendationPlace? =
        (card as? RecommendationCard.Place)?.place?.place?.takeIf { it.isMappable }

    private fun hasCurrentSession(session: CardSession, current: TripSnapshot): Boolean =
        session == CardSession.from(current) &&
            current.motion != TripMotion.UNKNOWN &&
            current.quality[TripSignal.UX_RESTRICTIONS] == SignalStatus.AVAILABLE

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

    private fun TripSnapshot.summary(): RecommendationCard.Summary? {
        val progress = routeProgress ?: return null
        val destination = navigation.destination ?: return null
        if (!navigation.guiding || vehicleGps.blocksRouteDecisions) return null
        return RecommendationCard.Summary(
            destination.name,
            progress.remainingMeters,
            progress.remainingSeconds,
            vehicle.rangeMeters.value?.takeIf {
                quality[TripSignal.RANGE] == SignalStatus.AVAILABLE
            },
        )
    }

    private companion object {
        const val PLACE_TTL = 60_000L
        const val SUMMARY_TTL = 15_000L
    }
}
