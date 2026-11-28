package au.edu.jcu.assessment.studyflow.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Settings
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import au.edu.jcu.assessment.studyflow.domain.model.Difficulty
import au.edu.jcu.assessment.studyflow.domain.model.QuizConfig
import au.edu.jcu.assessment.studyflow.domain.model.Subjects
import kotlinx.serialization.Serializable

/*
 * Type-safe routes (Navigation 2.8+). Each destination is a Kotlin object/class instead of a magic string,
 * so a wrong argument type is a COMPILE error instead of a runtime crash.
 * Only primitives are used as arguments: complex data is loaded from Room by id.
 */

// ----- Bottom navigation destinations -----
@Serializable data object HomeRoute
@Serializable data object LearnRoute
@Serializable data object ProgressRoute
@Serializable data object SettingsRoute

// ----- Other destinations -----
@Serializable
data class QuizRoute(
    val categoryId: Int,
    /** Difficulty.apiValue ("easy" / "medium" / "hard"). */
    val difficulty: String,
    val questionCount: Int,
    val savedOnly: Boolean = false
)

@Serializable data class QuizResultsRoute(val sessionId: Long)
@Serializable data object RevisionRoute
@Serializable data object TimerRoute
@Serializable data object CalendarRoute
@Serializable data object HistoryRoute
@Serializable data object LofiRoute

fun QuizRoute.toConfig(): QuizConfig = QuizConfig(
    subject = Subjects.byId(categoryId) ?: Subjects.InformationTechnology,
    difficulty = Difficulty.fromApi(difficulty) ?: Difficulty.MEDIUM,
    questionCount = questionCount,
    practiseSavedOnly = savedOnly
)

/** The four tabs. [route] is an instance of the serializable route class. */
enum class TopLevelDestination(
    val label: String,
    val route: Any,
    val isRoute: (NavDestination) -> Boolean,
    val icon: ImageVector
) {
    HOME("Home", HomeRoute, { it.hasRoute<HomeRoute>() }, Icons.Filled.Home),
    LEARN("Learn", LearnRoute, { it.hasRoute<LearnRoute>() }, Icons.Filled.School),
    PROGRESS("Progress", ProgressRoute, { it.hasRoute<ProgressRoute>() }, Icons.Filled.BarChart),
    SETTINGS("Settings", SettingsRoute, { it.hasRoute<SettingsRoute>() }, Icons.Filled.Settings)
}
