package dev.klyves.pleos.gildongi.output.presentation

import androidx.annotation.StringRes
import dev.klyves.pleos.gildongi.R
import dev.klyves.pleos.gildongi.agent.contract.PlaceRequest
import dev.klyves.pleos.gildongi.agent.contract.TourContentType

internal val PlaceRequest.label: Int
    @StringRes get() = when (this) {
        PlaceRequest.CONTEXTUAL -> R.string.recommendation_contextual
        PlaceRequest.ATTRACTION -> R.string.recommendation_attraction
        PlaceRequest.EVENT -> R.string.recommendation_event
        PlaceRequest.LODGING -> R.string.recommendation_lodging
        PlaceRequest.RESTAURANT -> R.string.recommendation_restaurant
        PlaceRequest.CAFE -> R.string.recommendation_cafe
        PlaceRequest.PARKING -> R.string.recommendation_parking
        PlaceRequest.CONVENIENCE -> R.string.recommendation_convenience
        PlaceRequest.SHORT_BREAK -> R.string.recommendation_break
    }

internal val TourContentType.label: Int
    @StringRes get() = when (this) {
        TourContentType.ATTRACTION -> R.string.recommendation_attraction
        TourContentType.CULTURE -> R.string.recommendation_culture
        TourContentType.EVENT -> R.string.recommendation_event
        TourContentType.LEISURE -> R.string.recommendation_leisure
        TourContentType.LODGING -> R.string.recommendation_lodging
    }
