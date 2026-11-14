package dev.klyves.pleos.gildongi.agent.runtime

import dev.klyves.pleos.gildongi.agent.contract.GildongiAgentExecutor
import dev.klyves.pleos.gildongi.agent.contract.GildongiAgentInput
import dev.klyves.pleos.gildongi.agent.contract.GildongiJourneyPolicy
import dev.klyves.pleos.gildongi.agent.contract.GildongiPreparedRecommendation
import dev.klyves.pleos.gildongi.agent.contract.GildongiRecommendationModelProvider
import dev.klyves.pleos.gildongi.agent.contract.GildongiRouteQuery
import dev.klyves.pleos.gildongi.agent.contract.PlacePoint
import dev.klyves.pleos.gildongi.agent.contract.PlaceRequest
import dev.klyves.pleos.gildongi.agent.contract.RecommendationPlace
import dev.klyves.pleos.gildongi.agent.contract.RecommendationPlaces
import dev.klyves.pleos.gildongi.agent.contract.RecommendationProviderError
import dev.klyves.pleos.gildongi.agent.contract.RecommendationResult
import dev.klyves.pleos.gildongi.agent.contract.RecommendationStatus
import dev.klyves.pleos.gildongi.agent.contract.RoadEstimate
import dev.klyves.pleos.gildongi.agent.contract.VerifiedPlace
import dev.klyves.pleos.gildongi.agent.policy.GildongiLookupPolicy
import dev.klyves.pleos.gildongi.agent.policy.GildongiSelectionPolicy
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeoutOrNull
import timber.log.Timber

private const val ROUTE_BATCH_SIZE = 3
private const val MAX_ROUTE_CANDIDATES = ROUTE_BATCH_SIZE * 2

internal class RecommendationEngine(
    private val places: RecommendationPlaces,
    private val modelProvider: GildongiRecommendationModelProvider,
    private val elapsed: () -> Long,
) : GildongiAgentExecutor {
    private data class SearchResults(
        val category: PlaceRequest,
        val places: List<RecommendationPlace>,
    )

    private data class NearbyPlace(
        val place: RecommendationPlace,
        val category: PlaceRequest,
        val distance: Float,
    )

    override suspend fun execute(
        input: GildongiAgentInput,
        prepared: GildongiPreparedRecommendation,
    ): RecommendationResult {
        val request = input.request
        val origin = prepared.origin
        val destination = prepared.destination
        val plan = prepared.plan
        val models = modelProvider.load()
        if (models == null || (request == PlaceRequest.SHORT_BREAK && !models.hasClaude)) {
            return RecommendationResult(RecommendationStatus.NEEDS_KEY)
        }
        return withTimeoutOrNull(if (request == PlaceRequest.SHORT_BREAK) 10_000L else 8_000L) {
            val kind = if (request == PlaceRequest.SHORT_BREAK) {
                val modelStart = elapsed()
                val lookup = models.selectLookup(GildongiLookupPolicy.shortBreak)
                Timber.tag("GildongiRecommendation").i("claudeMs=%d", elapsed() - modelStart)
                lookup
                    ?: return@withTimeoutOrNull RecommendationResult(RecommendationStatus.DEFERRED)
            } else {
                request
            }
            val center = destination ?: origin
            val started = elapsed()
            val results = if (kind == PlaceRequest.CONTEXTUAL) {
                searchTogether(plan?.categories.orEmpty(), center, prepared.policy)
            } else {
                listOf(SearchResults(kind, places.search(prepared.policy.query(kind, center))))
            }
            val policy = prepared.policy
            val radius = policy.searchRadiusMeters
            val nearby = shortlist(results, center, radius, input.recentPlaceIds)
            val lookedUpAt = elapsed()
            Timber.tag(
                "GildongiRecommendation",
            ).i(
                "lookupMs=%d shortlist=%d categories=%s",
                lookedUpAt - started,
                nearby.size,
                results.joinToString { "${it.category}=${it.places.size}" },
            )
            if (nearby.isEmpty()) {
                return@withTimeoutOrNull RecommendationResult(RecommendationStatus.NO_PLACE)
            }

            val verified = mutableListOf<VerifiedPlace>()
            val preferred = plan?.preferred.orEmpty()
            var routeChecks = 0
            val finished = withTimeoutOrNull(4_500L) {
                val direct = destination?.let {
                    places.route(
                        GildongiRouteQuery(origin, it, validation = policy.routeValidation),
                    )
                        ?: run {
                            Timber.tag("GildongiRecommendation").i("directRoute=unavailable")
                            return@withTimeoutOrNull false
                        }
                }
                for ((index, candidate) in nearby.withIndex()) {
                    // Spend the second batch only when no first-batch route was accepted.
                    if (index == ROUTE_BATCH_SIZE && verified.isNotEmpty()) break
                    val (place, category) = candidate
                    routeChecks++
                    val road = places.route(
                        GildongiRouteQuery(
                            origin,
                            destination ?: place.approach,
                            if (direct ==
                                null
                            ) {
                                null
                            } else {
                                place.approach
                            },
                            policy.routeValidation,
                        ),
                    )
                    if (road == null) {
                        Timber.tag("GildongiRecommendation").i(
                            "candidate=%d category=%s route=unavailable",
                            index,
                            category,
                        )
                        continue
                    }
                    val detour = direct?.let {
                        RoadEstimate(
                            (road.meters - it.meters).coerceAtLeast(0),
                            (road.seconds - it.seconds).coerceAtLeast(0),
                        )
                    }
                    val allowed = policy.accepts(detour ?: road)
                    Timber.tag("GildongiRecommendation").i(
                        "candidate=%d category=%s meters=%d seconds=%d detour=%s allowed=%s",
                        index,
                        category,
                        (detour ?: road).meters,
                        (detour ?: road).seconds,
                        detour != null,
                        allowed,
                    )
                    if (allowed) {
                        verified.add(
                            VerifiedPlace(place, road, detour, category, category in preferred),
                        )
                    }
                }
                true
            }
            Timber.tag("GildongiRecommendation").i(
                "routeMs=%d routeChecks=%d verified=%d",
                elapsed() - lookedUpAt,
                routeChecks,
                verified.size,
            )
            if (verified.isEmpty()) {
                val status = when (finished) {
                    true -> RecommendationStatus.NO_PLACE
                    false -> RecommendationStatus.DEFERRED
                    null -> RecommendationStatus.UNAVAILABLE
                }
                return@withTimeoutOrNull RecommendationResult(status)
            }
            val contextual = if (input.recentPlaceIds.isEmpty()) {
                verified
            } else {
                verified.filter { it.matchesContext }.ifEmpty { verified }
            }
            val fresh = contextual.filter { it.place.id !in input.recentPlaceIds }
            val ordered = GildongiSelectionPolicy.orderedCandidates(fresh.ifEmpty { contextual })

            val modelStart = elapsed()
            val selection = GildongiSelectionPolicy.request(kind, ordered)
            val choice = GildongiSelectionPolicy.accepted(models.select(selection), selection)
            Timber.tag("GildongiRecommendation").i("jevMs=%d", elapsed() - modelStart)
            if (choice ==
                "none"
            ) {
                return@withTimeoutOrNull RecommendationResult(RecommendationStatus.NO_PLACE)
            }
            val selected = ordered.indices.firstOrNull { "p$it" == choice }?.let(ordered::get)
            if (selected ==
                null
            ) {
                return@withTimeoutOrNull RecommendationResult(RecommendationStatus.DEFERRED)
            }
            RecommendationResult(RecommendationStatus.SELECTED, selected, lookedUpAt)
        } ?: RecommendationResult(RecommendationStatus.UNAVAILABLE)
    }

    private suspend fun searchTogether(
        categories: List<PlaceRequest>,
        center: PlacePoint,
        policy: GildongiJourneyPolicy,
    ): List<SearchResults> = coroutineScope {
        val lookups = categories.map { category ->
            async {
                try {
                    val candidates =
                        withTimeoutOrNull(3_250L) { places.search(policy.query(category, center)) }
                            ?: throw RecommendationProviderError("contextual_lookup")
                    Result.success(SearchResults(category, candidates))
                } catch (error: RecommendationProviderError) {
                    Result.failure(error)
                }
            }
        }.awaitAll()
        val successful = lookups.mapNotNull { it.getOrNull() }
        if (successful.all { it.places.isEmpty() }) {
            lookups.firstOrNull { it.isFailure }?.getOrThrow()
        }
        successful
    }

    private fun shortlist(
        results: List<SearchResults>,
        center: PlacePoint,
        radius: Int,
        recentPlaceIds: Set<String>,
    ): List<NearbyPlace> = results.flatMap { (category, places) ->
        places.distinctBy { it.id }
            .map { NearbyPlace(it, category, center.distanceTo(it.point)) }
            .filter { it.distance <= radius }
            .sortedWith(
                compareBy(
                    { it.place.id in recentPlaceIds },
                    { it.place.tour?.event?.daysUntilStart ?: 0 },
                    { it.distance },
                ),
            )
            .take(MAX_ROUTE_CANDIDATES)
            .mapIndexed { index, place -> index to place }
    }
        // Reserve the first route checks for the best candidate from each available category.
        .sortedWith(compareBy({ it.second.place.id in recentPlaceIds }, { it.first }))
        .map { it.second }
        .distinctBy { it.place.id }
        .take(MAX_ROUTE_CANDIDATES)
}
