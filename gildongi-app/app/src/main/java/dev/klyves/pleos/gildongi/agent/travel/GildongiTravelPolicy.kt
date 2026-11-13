package dev.klyves.pleos.gildongi.agent.travel

import dev.klyves.pleos.gildongi.agent.contract.GildongiJourneyPolicy
import dev.klyves.pleos.gildongi.agent.contract.GildongiPlaceQuery
import dev.klyves.pleos.gildongi.agent.contract.GildongiRouteValidation
import dev.klyves.pleos.gildongi.agent.contract.JourneyRecommendationPlan
import dev.klyves.pleos.gildongi.agent.contract.PlacePoint
import dev.klyves.pleos.gildongi.agent.contract.PlaceRequest
import dev.klyves.pleos.gildongi.agent.contract.RoadEstimate
import dev.klyves.pleos.gildongi.agent.policy.GildongiLookupPolicy

/** Travel lookup priorities and driving-access limits; shared execution lives in agent.runtime. */
internal object GildongiTravelPolicy : GildongiJourneyPolicy {
    override val searchRadiusMeters = TRAVEL_SEARCH_RADIUS_METERS
    override val routeValidation = GildongiRouteValidation(MAX_TRAVEL_ROAD_METERS, 100)

    override fun query(kind: PlaceRequest, center: PlacePoint): GildongiPlaceQuery =
        GildongiPlaceQuery(kind, center, searchRadiusMeters, GildongiLookupPolicy.keyword(kind))

    override fun accepts(estimate: RoadEstimate): Boolean =
        estimate.meters <= MAX_TRAVEL_ROAD_METERS && estimate.seconds <= 600

    fun matches(situationText: String): Boolean = travel.containsMatchIn(situationText) ||
        travelCues.any { (kind, cue) ->
            !cue.exclusion.containsMatchIn(situationText) &&
                (kind != PlaceRequest.LODGING || !dayTrip.containsMatchIn(situationText)) &&
                cue.mention.containsMatchIn(situationText)
        }

    private val travelCues = linkedMapOf(
        PlaceRequest.ATTRACTION to CategoryCue(
            "관광|명소|구경|둘러보|산책|박물관|유적|\\b(?:sightseeing|attractions?|museums?)\\b",
        ),
        PlaceRequest.EVENT to CategoryCue(
            "축제|행사|전시|공연|콘서트|페스티벌|\\b(?:events?|festivals?|exhibitions?|concerts?)\\b",
        ),
        PlaceRequest.LODGING to CategoryCue(
            "숙박|숙소|호텔|펜션|리조트|게스트하우스|캠핑|차박|하룻밤|묵[을으고]|[1-9]\\d*\\s*박|" +
                "\\b(?:lodging|hotels?|overnight|guesthouses?|camping)\\b",
        ),
    )

    // Cafés and restaurants enrich travel lookups without overriding a commute cue.
    private val placeCues = travelCues + linkedMapOf(
        PlaceRequest.CAFE to CategoryCue(
            "카페|커피|찻집|\\b(?:caf[eé]s?|coffee|teahouses?)\\b",
        ),
        PlaceRequest.RESTAURANT to CategoryCue(
            "식당|음식점|맛집|식사|\\b(?:restaurants?|dining|meals?)\\b",
        ),
    )
    private val dayTrip =
        Regex("당일\\s*(?:치기|여행|나들이)|\\bday[- ]trip\\b", RegexOption.IGNORE_CASE)
    private val travel =
        Regex("여행|나들이|데이트|\\b(?:trip|travel|vacation)\\b", RegexOption.IGNORE_CASE)

    fun plan(situationText: String): JourneyRecommendationPlan {
        val allowed = placeCues.filter { (kind, cue) ->
            !cue.exclusion.containsMatchIn(situationText) &&
                (kind != PlaceRequest.LODGING || !dayTrip.containsMatchIn(situationText))
        }
        val named = allowed.filterValues { it.mention.containsMatchIn(situationText) }.keys
        val preferred = named.ifEmpty {
            allowed.keys - PlaceRequest.LODGING
        }
        val categories = preferred + allowed.keys
        return JourneyRecommendationPlan(categories.toList(), preferred)
    }

    private class CategoryCue(words: String) {
        val mention = Regex(words, RegexOption.IGNORE_CASE)
        val exclusion = Regex(
            "(?:$words)\\s*(?:은|는|이|가|을|를)?\\s*" +
                "(?:필요\\s*(?:가\\s*)?없|없이|안\\s*[하해할]|빼|제외|말고)|" +
                "\\b(?:no|without|skip)\\s+(?:$words)",
            RegexOption.IGNORE_CASE,
        )
    }
}

internal const val MAX_TRAVEL_ROAD_METERS = 4_000
internal const val TRAVEL_SEARCH_RADIUS_METERS = 3_000
