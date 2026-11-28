package au.edu.jcu.assessment.studyflow.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import au.edu.jcu.assessment.studyflow.di.AppContainer
import au.edu.jcu.assessment.studyflow.domain.model.UserSettings
import au.edu.jcu.assessment.studyflow.ui.calendar.CalendarScreen
import au.edu.jcu.assessment.studyflow.ui.calendar.CalendarViewModel
import au.edu.jcu.assessment.studyflow.ui.history.HistoryScreen
import au.edu.jcu.assessment.studyflow.ui.history.HistoryViewModel
import au.edu.jcu.assessment.studyflow.ui.home.HomeScreen
import au.edu.jcu.assessment.studyflow.ui.home.HomeViewModel
import au.edu.jcu.assessment.studyflow.ui.learn.LearnScreen
import au.edu.jcu.assessment.studyflow.ui.learn.LearnViewModel
import au.edu.jcu.assessment.studyflow.ui.lofi.LofiScreen
import au.edu.jcu.assessment.studyflow.ui.lofi.LofiViewModel
import au.edu.jcu.assessment.studyflow.ui.navigation.CalendarRoute
import au.edu.jcu.assessment.studyflow.ui.navigation.HistoryRoute
import au.edu.jcu.assessment.studyflow.ui.navigation.HomeRoute
import au.edu.jcu.assessment.studyflow.ui.navigation.LearnRoute
import au.edu.jcu.assessment.studyflow.ui.navigation.LofiRoute
import au.edu.jcu.assessment.studyflow.ui.navigation.ProgressRoute
import au.edu.jcu.assessment.studyflow.ui.navigation.QuizResultsRoute
import au.edu.jcu.assessment.studyflow.ui.navigation.QuizRoute
import au.edu.jcu.assessment.studyflow.ui.navigation.RevisionRoute
import au.edu.jcu.assessment.studyflow.ui.navigation.SettingsRoute
import au.edu.jcu.assessment.studyflow.ui.navigation.TimerRoute
import au.edu.jcu.assessment.studyflow.ui.navigation.TopLevelDestination
import au.edu.jcu.assessment.studyflow.ui.navigation.navigateSafely
import au.edu.jcu.assessment.studyflow.ui.navigation.navigateToTopLevel
import au.edu.jcu.assessment.studyflow.ui.navigation.rememberViewModel
import au.edu.jcu.assessment.studyflow.ui.navigation.toConfig
import au.edu.jcu.assessment.studyflow.ui.progress.ProgressScreen
import au.edu.jcu.assessment.studyflow.ui.progress.StatisticsViewModel
import au.edu.jcu.assessment.studyflow.ui.quiz.QuizScreen
import au.edu.jcu.assessment.studyflow.ui.quiz.QuizViewModel
import au.edu.jcu.assessment.studyflow.ui.results.ResultsScreen
import au.edu.jcu.assessment.studyflow.ui.results.ResultsViewModel
import au.edu.jcu.assessment.studyflow.ui.revision.RevisionScreen
import au.edu.jcu.assessment.studyflow.ui.revision.RevisionViewModel
import au.edu.jcu.assessment.studyflow.ui.settings.SettingsScreen
import au.edu.jcu.assessment.studyflow.ui.settings.SettingsViewModel
import au.edu.jcu.assessment.studyflow.ui.theme.StudyFlowTheme
import au.edu.jcu.assessment.studyflow.ui.timer.TimerScreen
import au.edu.jcu.assessment.studyflow.ui.timer.TimerViewModel

/**
 * App entry point. Takes the [AppContainer] as a parameter so UI tests can supply fake repositories.
 * The theme follows the persisted theme preference (System / Light / Dark).
 */
@Composable
fun StudyFlowApp(container: AppContainer) {
    val settings by container.settingsRepository.settings
        .collectAsStateWithLifecycle(initialValue = UserSettings())
    StudyFlowTheme(themeMode = settings.themeMode) {
        Surface(color = MaterialTheme.colorScheme.background) {
            StudyFlowNavigation(container)
        }
    }
}

@Composable
private fun StudyFlowNavigation(container: AppContainer) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val destination = backStackEntry?.destination

    // The bottom bar is only shown on the four top-level tabs (hidden during a quiz, results, etc.).
    val showBottomBar = TopLevelDestination.entries.any { tab ->
        destination?.hierarchy?.any { tab.isRoute(it) } == true
    }

    // Scoped to the Activity (not a screen) so a running focus timer survives navigation.
    val timerViewModel = rememberViewModel {
        TimerViewModel(container.settingsRepository, container.studySessionRepository, container.monotonicClock)
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    TopLevelDestination.entries.forEach { tab ->
                        val selected = destination?.hierarchy?.any { tab.isRoute(it) } == true
                        NavigationBarItem(
                            selected = selected,
                            onClick = { if (!selected) navController.navigateToTopLevel(tab.route) },
                            icon = { Icon(tab.icon, contentDescription = null) },
                            label = { Text(tab.label) },
                            colors = NavigationBarItemDefaults.colors(
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                selectedTextColor = MaterialTheme.colorScheme.onSurface
                            ),
                            modifier = Modifier.testTag("tab_${tab.label}")
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        StudyFlowNavHost(navController, container, timerViewModel, Modifier.padding(innerPadding))
    }
}

@Composable
private fun StudyFlowNavHost(
    navController: NavHostController,
    container: AppContainer,
    timerViewModel: TimerViewModel,
    modifier: Modifier
) {
    NavHost(navController = navController, startDestination = HomeRoute, modifier = modifier) {

        composable<HomeRoute> {
            val viewModel = rememberViewModel {
                HomeViewModel(
                    container.settingsRepository,
                    container.statisticsRepository,
                    container.recommendationRepository,
                    container.revisionRepository,
                    container.calendarRepository,
                    container.motivationRepository,
                    container.clock
                )
            }
            HomeScreen(
                viewModel = viewModel,
                onStartQuiz = { navController.navigateToTopLevel(LearnRoute) },
                onOpenRevision = { navController.navigateSafely(RevisionRoute) },
                onOpenTimer = { navController.navigateSafely(TimerRoute) },
                onOpenCalendar = { navController.navigateSafely(CalendarRoute) },
                onOpenLofi = { navController.navigateSafely(LofiRoute) }
            )
        }

        composable<LearnRoute> {
            val viewModel = rememberViewModel {
                LearnViewModel(
                    container.settingsRepository,
                    container.recommendationRepository,
                    container.quizRepository
                )
            }
            LearnScreen(
                viewModel = viewModel,
                onStartQuiz = { subjectId, difficulty, count, savedOnly ->
                    navController.navigateSafely(
                        QuizRoute(
                            subjectId,
                            difficulty.apiValue,
                            count,
                            savedOnly
                        )
                    )
                },
                onOpenRevision = { navController.navigateSafely(RevisionRoute) },
                onOpenHistory = { navController.navigateSafely(HistoryRoute) }
            )
        }

        composable<ProgressRoute> {
            val viewModel =
                rememberViewModel { StatisticsViewModel(container.statisticsRepository) }
            ProgressScreen(
                viewModel = viewModel,
                onOpenHistory = { navController.navigateSafely(HistoryRoute) },
                onStartLearning = { navController.navigateToTopLevel(LearnRoute) }
            )
        }

        composable<SettingsRoute> {
            val viewModel = rememberViewModel {
                SettingsViewModel(
                    container.settingsRepository,
                    container.learningHistoryRepository
                )
            }
            SettingsScreen(viewModel)
        }

        composable<QuizRoute> { entry ->
            val route = entry.toRoute<QuizRoute>()
            val viewModel = rememberViewModel {
                QuizViewModel(
                    route.toConfig(),
                    container.quizRepository,
                    container.settingsRepository,
                    container.clock,
                    container.monotonicClock
                )
            }
            QuizScreen(
                viewModel = viewModel,
                onExit = { navController.popBackStack() },
                onFinished = { sessionId ->
                    // Replace the quiz with its results so "back" never returns to a finished quiz.
                    navController.navigate(QuizResultsRoute(sessionId)) {
                        popUpTo<QuizRoute> { inclusive = true }
                        launchSingleTop = true
                    }
                }
            )
        }

        composable<QuizResultsRoute> { entry ->
            val route = entry.toRoute<QuizResultsRoute>()
            val viewModel =
                rememberViewModel { ResultsViewModel(route.sessionId, container.quizRepository) }
            ResultsScreen(
                viewModel = viewModel,
                onRetry = { categoryId, difficulty, count ->
                    navController.navigate(
                        QuizRoute(
                            categoryId,
                            difficulty.apiValue,
                            count,
                            false
                        )
                    ) {
                        popUpTo<QuizResultsRoute> { inclusive = true }
                        launchSingleTop = true
                    }
                },
                onOpenRevision = { navController.navigateSafely(RevisionRoute) },
                onDone = { navController.navigateToTopLevel(HomeRoute) },
                onBack = { navController.popBackStack() }
            )
        }

        composable<RevisionRoute> {
            val viewModel = rememberViewModel { RevisionViewModel(container.revisionRepository) }
            RevisionScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
                onStartQuiz = { navController.navigateToTopLevel(LearnRoute) }
            )
        }

        composable<TimerRoute> {
            TimerScreen(
                viewModel = timerViewModel,
                onBack = { navController.popBackStack() },
                onOpenLofi = { navController.navigateSafely(LofiRoute) }
            )
        }

        composable<CalendarRoute> {
            val viewModel = rememberViewModel {
                CalendarViewModel(
                    container.calendarRepository,
                    container.clock
                )
            }
            CalendarScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
        }

        composable<HistoryRoute> {
            val viewModel = rememberViewModel { HistoryViewModel(container.quizRepository) }
            HistoryScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
                onOpenResult = { id -> navController.navigateSafely(QuizResultsRoute(id)) }
            )
        }

        composable<LofiRoute> {
            val viewModel = rememberViewModel { LofiViewModel(container.lofiPlayerController) }
            LofiScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
        }
    }
}
