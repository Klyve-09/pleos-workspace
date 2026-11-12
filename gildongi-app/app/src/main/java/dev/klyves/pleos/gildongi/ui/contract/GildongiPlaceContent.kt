package dev.klyves.pleos.gildongi.ui.contract

import android.content.Context
import coil3.ImageLoader
import coil3.request.ImageRequest
import dev.klyves.pleos.gildongi.agent.contract.PlacePhoto
import dev.klyves.pleos.gildongi.agent.contract.RecommendationPlace
import dev.klyves.pleos.gildongi.agent.contract.TourPlace
import dev.klyves.pleos.gildongi.agent.contract.TourPlaceDetails

internal interface GildongiPlaceContent {
    suspend fun photo(place: RecommendationPlace): PlacePhoto?
    suspend fun details(tour: TourPlace): TourPlaceDetails?
}

internal interface GildongiPhotoImages {
    fun loader(context: Context): ImageLoader
    fun request(context: Context, photo: PlacePhoto): ImageRequest
}
