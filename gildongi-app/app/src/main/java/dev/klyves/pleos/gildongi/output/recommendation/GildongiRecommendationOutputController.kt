package dev.klyves.pleos.gildongi.output.recommendation

import dev.klyves.pleos.gildongi.agent.contract.GildongiAgentResult
import dev.klyves.pleos.gildongi.agent.contract.GildongiClock
import dev.klyves.pleos.gildongi.agent.contract.GildongiJourneySession
import dev.klyves.pleos.gildongi.agent.contract.GildongiRequestSource
import dev.klyves.pleos.gildongi.agent.contract.PlacePoint
import dev.klyves.pleos.gildongi.agent.contract.RecommendationPlace
import dev.klyves.pleos.gildongi.agent.contract.RecommendationStatus
import dev.klyves.pleos.gildongi.agent.policy.GildongiRecommendationContextPolicy
import dev.klyves.pleos.gildongi.context.model.TripSignal
import dev.klyves.pleos.gildongi.context.model.TripSnapshot
import dev.klyves.pleos.gildongi.output.navigation.GildongiRecommendationNavigation
import dev.klyves.pleos.gildongi.output.policy.VehiclePresentation
import dev.klyves.pleos.gildongi.output.speech.RecommendationVoiceReply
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

internal class GildongiRecommendationOutputController(
    private val scope: CoroutineScope,
    private val memory: RecommendationMemory,
    private val snapshot: () -> TripSnapshot,
    private val isParked: () -> Boolean,
    private val navigation: GildongiRecommendationNavigation,
    private val speechAllowed: () -> Boolean,
    private val onRead: (RecommendationCardEntry) -> Unit,
    private val onVoiceReply: (RecommendationVoiceReply) -> Unit,
    private val onOutputChanged: () -> Unit,
    private val isRunning: () -> Boolean,
    private val isResultCurrent: (GildongiAgentResult) -> Boolean,
    private val clock: GildongiClock,
) {
    private val mutableState = MutableStateFlow(RecommendationOutput())
    val state = mutableState.asStateFlow()
    private val cards = mutableListOf<RecommendationCardEntry>()
    private var shownId: Long? = null
    private var confirmation: DestinationConfirmation? = null
    private var expiry: Job? = null
    private var status = RecommendationStatus.IDLE
    private var presentation = VehiclePresentation.UNKNOWN
    private val mapState get() = navigation.state.value.navigation

    init {
        navigation.setMarkerListener(::selectMarker)
    }

    fun showStatus(value: RecommendationStatus) = show(value)

    fun accept(completed: GildongiAgentResult) {
        if (!isResultCurrent(completed)) return
        val input = completed.input
        val result = completed.result
        val expiresAt = result.lookedUpAt + PLACE_TTL
        val place = result.selected?.takeIf { clock.now().elapsedMillis < expiresAt }
        val finishedStatus = if (place == null &&
            result.selected != null
        ) {
            RecommendationStatus.EXPIRED
        } else {
            result.status
        }
        if (place != null) {
            memory.rememberPlace(input.session, completed.prepared.destination, place.place.id)
            add(
                RecommendationCardEntry(
                    input.requestId,
                    input.session,
                    RecommendationCard.Place(place),
                    expiresAt,
                    completed.prepared.origin,
                    completed.prepared.destination,
                ),
                showNow = isParked(),
            )
        } else {
            show(finishedStatus)
        }
        val automatic = input.source == GildongiRequestSource.AUTOMATIC
        val shouldRead = input.source == GildongiRequestSource.GLEO ||
            (automatic && place != null && memory.claimAutomaticSpeech(place.place.id))
        if (shouldRead && completed.voiceAllowed) {
            val reply = RecommendationVoiceReply(finishedStatus, place, automatic) {
                canInteract(snapshot()) &&
                    isResultCurrent(completed) &&
                    memory.sequence == input.requestId &&
                    status == finishedStatus &&
                    (place == null || canContinueSpeech(input.requestId))
            }
            if (reply.isCurrent()) onVoiceReply(reply)
        }
    }

    fun showSummary(expectedRevision: Long) {
        val current = snapshot()
        val session = GildongiJourneySession.from(current) ?: return
        if (!canInteract(current) || session.revision != expectedRevision || isRunning()) return
        val summary = current.summary() ?: return
        add(
            RecommendationCardEntry(
                ++memory.sequence,
                session,
                summary,
                clock.now().elapsedMillis + SUMMARY_TTL,
            ),
        )
    }

    fun showChecklist(expectedRevision: Long) {
        val current = snapshot()
        val session = GildongiJourneySession.from(current) ?: return
        if (!canInteract(current) ||
            session.revision != expectedRevision ||
            memory.saved.isEmpty() ||
            isRunning()
        ) {
            return
        }
        val names = memory.saved.values.toList().takeLast(5).map { it.name }
        add(
            RecommendationCardEntry(
                ++memory.sequence,
                session,
                RecommendationCard.Checklist(names),
                clock.now().elapsedMillis + PLACE_TTL,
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
                memory.save(place, clock.now().utcMillis)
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
            val session = GildongiJourneySession.from(
                latest,
            )?.copy(route = target.entry.session.route)
            canInteract(latest) &&
                session == target.entry.session &&
                mapState.mapGeneration == target.mapGeneration &&
                mapState.routeRevision == target.routeRevision &&
                isCurrentPlace(target.entry, latest) &&
                clock.now().elapsedMillis < target.entry.expiresAt
        }
    }

    fun onPresentation(value: VehiclePresentation) {
        if (presentation == value) return
        presentation = value
        onTripUpdated(snapshot(), invalidateActions = true)
    }

    fun onTripUpdated(current: TripSnapshot, invalidateActions: Boolean = false) {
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
        expiry?.cancel()
        expiry = null
        cards.clear()
        shownId = null
        confirmation = null
        show(RecommendationStatus.IDLE)
    }

    private fun restore(current: TripSnapshot) {
        if (memory.cardsForRecreation.isEmpty() || !canInteract(current)) return
        val session = GildongiJourneySession.from(current) ?: return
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
                delay((deadline - clock.now().elapsedMillis).coerceAtLeast(0))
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
        navigation.setMarkers(markers, selected?.providerId)
    }

    private fun isCurrent(entry: RecommendationCardEntry, trip: TripSnapshot): Boolean {
        if (clock.now().elapsedMillis >= entry.expiresAt ||
            !hasCurrentSession(entry.session, trip)
        ) {
            return false
        }
        return when (entry.card) {
            is RecommendationCard.Place -> isCurrentPlace(entry, trip) &&
                (entry.destination == null || trip.confirmedDestination() == entry.destination)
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

    private fun hasCurrentSession(session: GildongiJourneySession, current: TripSnapshot): Boolean =
        GildongiRecommendationContextPolicy.hasCurrentSession(session, current)

    private fun canInteract(current: TripSnapshot): Boolean =
        GildongiRecommendationContextPolicy.canInteract(current, isParked())

    private fun TripSnapshot.origin(): PlacePoint? =
        GildongiRecommendationContextPolicy.origin(this, clock.now())

    // A brief ETA refresh gap does not change the destination used for a verified card.
    // New requests still require current ETA through the Agent's preparation policy.
    private fun TripSnapshot.confirmedDestination(): PlacePoint? =
        navigation.destination?.takeIf { navigation.guiding }?.let {
            PlacePoint(it.latitude, it.longitude).takeIf { point -> point.isValid }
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
