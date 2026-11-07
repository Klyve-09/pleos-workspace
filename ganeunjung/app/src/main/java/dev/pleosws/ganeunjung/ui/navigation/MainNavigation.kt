package dev.pleosws.ganeunjung.ui.navigation

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import dev.pleosws.ganeunjung.ui.about.AboutDialog
import dev.pleosws.ganeunjung.ui.home.HomeRoute

@Composable
fun MainNavigation(modifier: Modifier = Modifier) {
    val backStack = rememberNavBackStack(NavigationRoute.Home)
    val restoredAbout = remember { backStack.removeAll { it == NavigationRoute.About } }
    var aboutOpen by rememberSaveable { mutableStateOf(restoredAbout) }
    val navigateBack = {
        if (backStack.size > 1) {
            backStack.removeLastOrNull()
        }
        Unit
    }

    NavDisplay(
        modifier = modifier.fillMaxSize(),
        backStack = backStack,
        onBack = navigateBack,
        entryDecorators = listOf(
            rememberSaveableStateHolderNavEntryDecorator(),
            rememberViewModelStoreNavEntryDecorator(),
        ),
        entryProvider = entryProvider {
            entry<NavigationRoute.Home> {
                HomeRoute(
                    onAboutClick = { aboutOpen = true },
                )
            }
        },
    )
    if (aboutOpen) {
        AboutDialog(onClose = { aboutOpen = false })
    }
}
