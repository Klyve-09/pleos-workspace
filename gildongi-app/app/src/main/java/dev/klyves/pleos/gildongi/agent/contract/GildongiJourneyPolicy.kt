package dev.klyves.pleos.gildongi.agent.contract

/** Limits shared by the single recommendation pipeline and its journey-specific policies. */
internal interface GildongiJourneyPolicy {
    val searchRadiusMeters: Int
    val routeValidation: GildongiRouteValidation

    fun query(kind: PlaceRequest, center: PlacePoint): GildongiPlaceQuery

    fun accepts(estimate: RoadEstimate): Boolean
}
