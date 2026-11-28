package au.edu.jcu.assessment.studyflow.ui.navigation

import androidx.compose.runtime.Composable
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavController
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavOptionsBuilder

/**
 * Switching tabs the Material way:
 *  - popUpTo(start) + saveState/restoreState: each tab keeps its own scroll position and state
 *  - launchSingleTop: tapping the current tab again never stacks a duplicate copy
 */
fun NavController.navigateToTopLevel(route: Any) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

/**
 * Push a screen only if the current screen is fully visible (RESUMED). A fast double tap would otherwise
 * navigate twice and create two copies of the same destination on the back stack.
 */
fun NavController.navigateSafely(route: Any, builder: NavOptionsBuilder.() -> Unit = {}) {
    if (currentBackStackEntry?.lifecycle?.currentState == Lifecycle.State.RESUMED) {
        navigate(route) {
            launchSingleTop = true
            builder()
        }
    }
}

/**
 * Creates a ViewModel with constructor injection. Replaces the boilerplate of writing a
 * ViewModelProvider.Factory class for every ViewModel; the ViewModel is kept across rotation.
 */
@Composable
inline fun <reified VM : ViewModel> rememberViewModel(key: String? = null, crossinline create: () -> VM): VM =
    viewModel(key = key, factory = viewModelFactory { initializer { create() } })
