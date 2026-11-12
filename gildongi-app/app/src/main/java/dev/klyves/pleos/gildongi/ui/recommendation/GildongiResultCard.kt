package dev.klyves.pleos.gildongi.ui.recommendation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.ui.res.stringResource
import dev.klyves.pleos.gildongi.R
import dev.klyves.pleos.gildongi.a2ui.renderer.GildongiResultSurface
import dev.klyves.pleos.gildongi.agent.contract.TourPlaceDetails
import dev.klyves.pleos.gildongi.output.presentation.label
import dev.klyves.pleos.gildongi.output.recommendation.RecommendationAction
import dev.klyves.pleos.gildongi.output.recommendation.RecommendationCard
import dev.klyves.pleos.gildongi.output.recommendation.RecommendationCardEntry
import dev.klyves.pleos.gildongi.output.recommendation.RecommendationOutput
import dev.klyves.pleos.gildongi.ui.cards.CardPhoto
import dev.klyves.pleos.gildongi.ui.cards.CardText
import dev.klyves.pleos.gildongi.ui.cards.LocalCardPhoto
import dev.klyves.pleos.gildongi.ui.composition.LocalGildongiPlaceContent
import dev.klyves.pleos.gildongi.ui.contract.GildongiPlaceContent

@Composable
internal fun GildongiResultCard(
    entry: RecommendationCardEntry,
    output: RecommendationOutput,
    onAction: (RecommendationAction, Long, Long) -> Unit,
    contentSource: GildongiPlaceContent? = null,
) {
    val position = if (output.count > 1) {
        stringResource(R.string.home_card_position, output.position, output.count)
    } else {
        ""
    }
    val card = entry.card
    val place = (card as? RecommendationCard.Place)?.place?.place
    val tour = place?.tour
    val source = contentSource ?: LocalGildongiPlaceContent.current
    // Start a fresh photo and details lookup when the current card or session changes.
    val (resolved, details) = key(entry.id, entry.session, place) {
        val photo by produceState<CardPhoto?>(null, place) {
            if (place != null) {
                value = source?.photo(place)?.takeIf { it.placeKey == place.id }?.let {
                    CardPhoto("${entry.id}:${it.id}", it)
                }
            }
        }
        val details by produceState<TourPlaceDetails?>(null, tour) {
            if (tour != null) value = source?.details(tour)
        }
        photo to details
    }
    val text = when (card) {
        is RecommendationCard.Place -> {
            val place = card.place.place
            val detour = card.place.detour
            val facts = detour?.let {
                stringResource(R.string.recommendation_detour, it.meters, it.seconds)
            } ?: stringResource(
                R.string.recommendation_road,
                card.place.road.meters,
                card.place.road.seconds,
            )
            val kind = if (card.place.category.commute) {
                R.string.recommendation_places
            } else {
                R.string.recommendation_stop
            }
            val eventDates = tour?.event?.let { event ->
                val label = if (event.daysUntilStart > 0) {
                    R.string.recommendation_event_upcoming
                } else {
                    R.string.recommendation_event_dates
                }
                stringResource(label, event.start.toString(), event.end.toString())
            }
            val source = if (tour == null) {
                R.string.recommendation_kakao_source
            } else {
                R.string.recommendation_tour_source
            }
            val lodgingTimes = listOfNotNull(
                details?.checkIn?.let {
                    stringResource(R.string.recommendation_lodging_check_in, it)
                },
                details?.checkOut?.let {
                    stringResource(R.string.recommendation_lodging_check_out, it)
                },
            ).joinToString(" · ")
            CardText(
                kind = stringResource(kind),
                title = place.name,
                body = listOfNotNull(
                    stringResource(tour?.type?.label ?: card.place.category.label),
                    place.address,
                    eventDates,
                    lodgingTimes,
                    facts,
                    tour?.phone?.let { stringResource(R.string.recommendation_place_phone, it) },
                    if (place.isMappable) "" else stringResource(R.string.recommendation_unmapped),
                )
                    .filter(String::isNotBlank).joinToString("\n"),
                source = stringResource(source),
                position = position,
                photo = resolved?.key.orEmpty(),
                saved = output.saved,
                selected = output.selected,
                overview = details?.overview.orEmpty(),
            )
        }
        is RecommendationCard.Summary -> CardText(
            stringResource(R.string.recommendation_summary),
            card.destination,
            listOfNotNull(
                stringResource(
                    R.string.recommendation_remaining,
                    card.remainingMeters,
                    card.remainingSeconds,
                ),
                card.rangeMeters?.let { stringResource(R.string.recommendation_range, it / 1000f) },
            ).joinToString("\n"),
            stringResource(R.string.recommendation_summary_source),
            position,
        )
        is RecommendationCard.Checklist -> CardText(
            stringResource(R.string.recommendation_checklist),
            stringResource(R.string.recommendation_saved_places),
            card.names.joinToString("\n") { "• $it" },
            position = position,
        )
    }
    val actions = buildList {
        if (card is RecommendationCard.Place) {
            if (!output.saved) add(RecommendationAction.SAVE)
            if (output.canShowOnMap) add(RecommendationAction.SHOW_ON_MAP)
            if (output.canConfirmDestination) add(RecommendationAction.SELECT)
        }
        if (card !is RecommendationCard.Checklist && output.canRead) add(RecommendationAction.READ)
        if (output.count > 1) add(RecommendationAction.NEXT)
    }

    CompositionLocalProvider(LocalCardPhoto provides resolved) {
        GildongiResultSurface(entry.id, output.actionRevision, text, actions, onAction)
    }
}
