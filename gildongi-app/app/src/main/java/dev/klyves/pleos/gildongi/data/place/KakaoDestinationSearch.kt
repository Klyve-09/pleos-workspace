package dev.klyves.pleos.gildongi.data.place

import dev.klyves.pleos.gildongi.agent.contract.PlacePoint
import dev.klyves.pleos.kakaonavi.NavigationDestination

/**
 * Resolves a destination name that Gleo extracted from an explicit guidance request.
 * The first Kakao keyword result near the vehicle is used; its access point becomes the target.
 */
internal class KakaoDestinationSearch(
    private val places: KakaoRecommendationPlaces = KakaoRecommendationPlaces(),
) {
    suspend fun find(name: String, center: PlacePoint): NavigationDestination? =
        places.searchKeyword(name, center).firstOrNull { it.point.isMappable }?.let { place ->
            val target = place.approach.takeIf { it.isMappable } ?: place.point
            NavigationDestination(
                place.name.take(MAX_NAME_CHARS),
                target.latitude,
                target.longitude,
            )
        }

    private companion object {
        // NavigationDestination accepts up to 100 characters.
        const val MAX_NAME_CHARS = 100
    }
}
