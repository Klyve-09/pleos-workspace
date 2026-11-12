package dev.klyves.pleos.gildongi.ui.contract

import dev.klyves.pleos.gildongi.output.recommendation.VehicleAdviceOutput
import kotlinx.coroutines.flow.StateFlow

internal interface GildongiVehicleRecommendationUi {
    val state: StateFlow<VehicleAdviceOutput>
    fun request()
    fun next()
    fun read()
    fun findPlace()
}
