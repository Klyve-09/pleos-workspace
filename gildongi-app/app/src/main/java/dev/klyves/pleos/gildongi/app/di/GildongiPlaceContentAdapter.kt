package dev.klyves.pleos.gildongi.app.di

import android.content.Context
import coil3.ImageLoader
import coil3.request.ImageRequest
import dev.klyves.pleos.gildongi.agent.contract.PlacePhoto
import dev.klyves.pleos.gildongi.agent.contract.RecommendationPlace
import dev.klyves.pleos.gildongi.agent.contract.TourPlace
import dev.klyves.pleos.gildongi.agent.contract.TourPlaceDetails
import dev.klyves.pleos.gildongi.data.photo.PlacePhotoProvider
import dev.klyves.pleos.gildongi.data.photo.RecommendationImages
import dev.klyves.pleos.gildongi.data.place.tour.TourApi
import dev.klyves.pleos.gildongi.ui.contract.GildongiPhotoImages
import dev.klyves.pleos.gildongi.ui.contract.GildongiPlaceContent

/** UI metadata and image ports are bound here; the UI controls only the current card's lifetime. */
internal class GildongiPlaceContentAdapter(
    private val photos: PlacePhotoProvider,
    private val tour: TourApi,
) : GildongiPlaceContent {
    constructor(
        context: Context,
    ) : this(PlacePhotoProvider.create(context), TourApi.create(context))
    override suspend fun photo(place: RecommendationPlace): PlacePhoto? = photos.find(place)
    override suspend fun details(tour: TourPlace): TourPlaceDetails? = this.tour.details(tour)
}

internal object GildongiCoilPhotoImages : GildongiPhotoImages {
    override fun loader(context: Context): ImageLoader = RecommendationImages.loader(context)
    override fun request(context: Context, photo: PlacePhoto): ImageRequest =
        RecommendationImages.request(context, photo)
}
