package dev.klyves.pleos.gildongi.ui.composition

import androidx.compose.runtime.staticCompositionLocalOf
import dev.klyves.pleos.gildongi.ui.contract.GildongiNavigationUi
import dev.klyves.pleos.gildongi.ui.contract.GildongiPhotoImages
import dev.klyves.pleos.gildongi.ui.contract.GildongiPlaceContent
import dev.klyves.pleos.gildongi.ui.contract.GildongiRecommendationUi
import dev.klyves.pleos.gildongi.ui.contract.GildongiVehicleRecommendationUi

internal val LocalGildongiRecommendations =
    staticCompositionLocalOf<GildongiRecommendationUi?> { null }
internal val LocalGildongiVehicleRecommendations =
    staticCompositionLocalOf<GildongiVehicleRecommendationUi?> { null }
val LocalGildongiNavigation = staticCompositionLocalOf<GildongiNavigationUi?> { null }
val LocalNavigationPermission = staticCompositionLocalOf<() -> Unit> { {} }

internal val LocalGildongiPlaceContent = staticCompositionLocalOf<GildongiPlaceContent?> { null }
internal val LocalGildongiPhotoImages = staticCompositionLocalOf<GildongiPhotoImages?> { null }
