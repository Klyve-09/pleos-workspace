package dev.klyves.pleos.gildongi.ui.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable
internal sealed interface NavigationRoute : NavKey {
    @Serializable
    data object Home : NavigationRoute

    // Decode tasks saved before About became a popup; the host migrates this key on restore.
    @Serializable
    data object About : NavigationRoute
}
