package dev.klyves.pleos.gildongi.agent.contract

/** Business lookup limits are decided by the Agent; adapters translate them to provider APIs. */
internal data class GildongiPlaceQuery(
    val kind: PlaceRequest,
    val center: PlacePoint,
    val radiusMeters: Int,
    val keyword: String = "",
    val eventWindowDays: Long = 7,
)

internal data class GildongiRouteValidation(
    val directEndpointCheckMeters: Int,
    val endpointToleranceMeters: Int,
)

internal data class GildongiRouteQuery(
    val origin: PlacePoint,
    val destination: PlacePoint,
    val via: PlacePoint? = null,
    val validation: GildongiRouteValidation,
)

internal data class GildongiSelectionOption(
    val id: String,
    val meters: Int,
    val seconds: Int,
    val description: String,
    val daysUntilEvent: Int? = null,
    val category: String? = null,
    val matchesContext: Boolean? = null,
    // Comparison value: non-events and ongoing events are 0; future events use days until start.
    val eventDayPriority: Int? = null,
)

internal data class GildongiSelectionRequest(
    val kind: PlaceRequest,
    val instructions: String,
    val options: List<GildongiSelectionOption>,
)

internal data class GildongiModelChoice(val choice: String, val confidence: Double)

internal data class GildongiLookupRequest(val kinds: List<PlaceRequest>, val instructions: String)

internal interface GildongiRecommendationModelSession {
    val hasClaude: Boolean
    suspend fun select(request: GildongiSelectionRequest): GildongiModelChoice?
    suspend fun selectLookup(request: GildongiLookupRequest): PlaceRequest?
}

internal interface GildongiRecommendationModelProvider {
    suspend fun load(): GildongiRecommendationModelSession?
}
