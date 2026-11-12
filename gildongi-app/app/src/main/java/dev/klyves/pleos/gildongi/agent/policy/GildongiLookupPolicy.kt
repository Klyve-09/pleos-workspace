package dev.klyves.pleos.gildongi.agent.policy

import dev.klyves.pleos.gildongi.agent.contract.GildongiLookupRequest
import dev.klyves.pleos.gildongi.agent.contract.PlaceRequest

internal object GildongiLookupPolicy {
    fun keyword(kind: PlaceRequest): String = when (kind) {
        PlaceRequest.ATTRACTION -> "관광명소"
        PlaceRequest.RESTAURANT -> "음식점"
        PlaceRequest.CAFE -> "카페"
        PlaceRequest.PARKING -> "주차장"
        PlaceRequest.CONVENIENCE -> "편의점"
        else -> ""
    }

    val shortBreak = GildongiLookupRequest(
        listOf(PlaceRequest.CAFE, PlaceRequest.RESTAURANT, PlaceRequest.ATTRACTION),
        "Choose a lookup category for a short driving break. Prefer a café when no other preference is given.",
    )
}
