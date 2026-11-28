package au.edu.jcu.assessment.studyflow.ui

import au.edu.jcu.assessment.studyflow.domain.model.CalendarEvent
import au.edu.jcu.assessment.studyflow.domain.model.CalendarEventType
import au.edu.jcu.assessment.studyflow.domain.model.DefaultDifficulty
import au.edu.jcu.assessment.studyflow.domain.model.RevisionCard
import au.edu.jcu.assessment.studyflow.domain.model.RevisionCardWithQuestion
import au.edu.jcu.assessment.studyflow.domain.model.RevisionStatus
import au.edu.jcu.assessment.studyflow.domain.model.RevisionSummary
import au.edu.jcu.assessment.studyflow.domain.model.ThemeMode
import au.edu.jcu.assessment.studyflow.domain.model.UserSettings
import au.edu.jcu.assessment.studyflow.fakes.FakeLearningHistoryRepository
import au.edu.jcu.assessment.studyflow.fakes.FakeMonotonicClock
import au.edu.jcu.assessment.studyflow.fakes.FakeRevisionRepository
import au.edu.jcu.assessment.studyflow.fakes.FakeSettingsRepository
import au.edu.jcu.assessment.studyflow.fakes.FakeStudySessionRepository
import au.edu.jcu.assessment.studyflow.fakes.MainDispatcherRule
import au.edu.jcu.assessment.studyflow.fakes.TestData
import au.edu.jcu.assessment.studyflow.ui.home.HomeUiState
import au.edu.jcu.assessment.studyflow.ui.home.toExamInfo
import au.edu.jcu.assessment.studyflow.ui.revision.RevisionViewModel
import au.edu.jcu.assessment.studyflow.ui.settings.SettingsViewModel
import au.edu.jcu.assessment.studyflow.ui.timer.TimerMode
import au.edu.jcu.assessment.studyflow.ui.timer.TimerViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.plus
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class OtherViewModelsTest {

    @get:Rule val mainRule = MainDispatcherRule()

    // ---------- Home state rules (no hard-coded numbers: everything is derived) ----------

    @Test fun `daily goal progress is safe when the goal is zero and clamps at 100 percent`() {
        assertEquals(0f, HomeUiState(dailyGoal = 0, answeredToday = 5).goalProgress, 0.0001f)
        assertEquals(0.6f, HomeUiState(dailyGoal = 20, answeredToday = 12).goalProgress, 0.0001f)
        assertEquals(1f, HomeUiState(dailyGoal = 10, answeredToday = 25).goalProgress, 0.0001f)
        assertEquals(0, HomeUiState(dailyGoal = 10, answeredToday = 25).remainingToGoal)
        assertTrue(HomeUiState(dailyGoal = 10, answeredToday = 10).goalReached)
        assertFalse(HomeUiState(dailyGoal = 0, answeredToday = 0).goalReached)
    }

    @Test fun `exam info reports days until, today and ongoing`() {
        val today = LocalDate.of(2026, 11, 27)
        fun exam(start: LocalDate, end: LocalDate) =
            CalendarEvent(1, "Exam Period", start, end, CalendarEventType.EXAM, "TR3")

        val upcoming = exam(today.plusDays(6), today.plusDays(8)).toExamInfo(today)
        assertEquals(6L, upcoming.daysUntilStart)
        assertFalse(upcoming.isOngoing)

        val ongoing = exam(today.minusDays(1), today.plusDays(1)).toExamInfo(today)
        assertTrue(ongoing.isOngoing)

        val startsToday = exam(today, today.plusDays(2)).toExamInfo(today)
        assertEquals(0L, startsToday.daysUntilStart)
        assertTrue(startsToday.isOngoing)
    }

    // ---------- Revision ----------

    private fun card(id: Long) = RevisionCardWithQuestion(
        RevisionCard(id, "q$id", 1, LocalDate.of(2026, 11, 27), RevisionStatus.LEARNING, 0, null),
        TestData.threeQuestions[(id - 1).toInt()]
    )

    private fun TestScope.collect(vm: RevisionViewModel) {
        // Keeps the stateIn(WhileSubscribed) flow active; Unconfined so every state change is applied immediately.
        vm.uiState.onEach { }.launchIn(backgroundScope + UnconfinedTestDispatcher(testScheduler))
    }

    @Test fun `revision shows no cards, caught up, and the next due card`() = runTest {
        val repo = FakeRevisionRepository()
        val vm = RevisionViewModel(repo)
        collect(vm)

        assertTrue(vm.uiState.value.hasNoCards)

        repo.summary.value = RevisionSummary(dueToday = 0, reviewedToday = 2, totalCards = 3, masteredCards = 1)
        assertTrue(vm.uiState.value.allCaughtUp)

        repo.due.value = listOf(card(1), card(2))
        repo.summary.value = RevisionSummary(2, 0, 3, 1)
        assertEquals(1L, vm.uiState.value.currentCard?.card?.id)
        assertFalse(vm.uiState.value.hasNoCards)
        assertFalse(vm.uiState.value.allCaughtUp)
    }

    @Test fun `the answer is hidden until revealed and hidden again after a review`() = runTest {
        val repo = FakeRevisionRepository()
        repo.due.value = listOf(card(1))
        repo.summary.value = RevisionSummary(1, 0, 1, 0)
        val vm = RevisionViewModel(repo)
        collect(vm)

        assertFalse(vm.uiState.value.isRevealed)
        vm.reveal()
        assertTrue(vm.uiState.value.isRevealed)

        vm.review(knewIt = true)
        assertEquals(listOf(1L to true), repo.reviews)
        assertFalse(vm.uiState.value.isRevealed)
        assertEquals(1, vm.uiState.value.reviewedThisSession)
    }

    @Test fun `Review Again is sent to the repository as not known`() = runTest {
        val repo = FakeRevisionRepository()
        repo.due.value = listOf(card(2))
        repo.summary.value = RevisionSummary(1, 0, 1, 0)
        val vm = RevisionViewModel(repo)
        collect(vm)
        vm.reveal()
        vm.review(knewIt = false)
        assertEquals(listOf(2L to false), repo.reviews)
    }

    @Test fun `reveal and review do nothing when there is no card`() = runTest {
        val repo = FakeRevisionRepository()
        val vm = RevisionViewModel(repo)
        collect(vm)
        vm.reveal()
        vm.review(true)
        assertFalse(vm.uiState.value.isRevealed)
        assertTrue(repo.reviews.isEmpty())
    }

    // ---------- Settings ----------

    @Test fun `settings changes are persisted through the repository`() = runTest {
        val settings = FakeSettingsRepository()
        val vm = SettingsViewModel(settings, FakeLearningHistoryRepository())

        vm.setThemeMode(ThemeMode.DARK)
        vm.setDefaultDifficulty(DefaultDifficulty.HARD)
        vm.setShowQuizTimer(false)

        assertEquals(ThemeMode.DARK, settings.state.value.themeMode)
        assertEquals(DefaultDifficulty.HARD, settings.state.value.defaultDifficulty)
        assertFalse(settings.state.value.showQuizTimer)
        assertEquals(ThemeMode.DARK, vm.uiState.value.settings.themeMode) // ViewModel mirrors the stored value
    }

    @Test fun `numeric settings are kept inside their allowed ranges`() = runTest {
        val settings = FakeSettingsRepository()
        val vm = SettingsViewModel(settings, FakeLearningHistoryRepository())
        vm.setQuestionCount(500)
        assertEquals(UserSettings.QUESTION_COUNT_RANGE.last, settings.state.value.questionCount)
        vm.setQuestionCount(-3)
        assertEquals(UserSettings.QUESTION_COUNT_RANGE.first, settings.state.value.questionCount)
        vm.setDailyGoal(1_000)
        assertEquals(UserSettings.DAILY_GOAL_RANGE.last, settings.state.value.dailyGoal)
    }

    @Test fun `deleting learning history calls the repository once and reports success`() = runTest {
        val history = FakeLearningHistoryRepository()
        val vm = SettingsViewModel(FakeSettingsRepository(), history)
        vm.deleteLearningHistory()
        assertEquals(1, history.deleteCalls)
        assertFalse(vm.uiState.value.isDeleting)
        assertNotNull(vm.uiState.value.message)
        vm.dismissMessage()
        assertNull(vm.uiState.value.message)
    }

    // ---------- Focus timer ----------

    @Test fun `completing a focus session saves its length, a break does not`() = runTest {
        val clock = FakeMonotonicClock(0)
        val sessions = FakeStudySessionRepository()
        val settings = FakeSettingsRepository(UserSettings(focusMinutes = 15, breakMinutes = 5))
        val vm = TimerViewModel(settings, sessions, clock, tickMillis = 1_000)

        assertEquals(15 * 60_000L, vm.uiState.value.remainingMillis)
        vm.start()
        assertTrue(vm.uiState.value.isRunning)

        clock.nowMillis = 15 * 60_000L + 1 // the deadline has passed
        advanceTimeBy(1_500)

        val done = vm.uiState.value
        assertFalse(done.isRunning)
        assertEquals(0L, done.remainingMillis)
        assertEquals(TimerMode.FOCUS, done.lastCompletedMode)
        assertEquals(1, done.completedFocusSessions)
        assertEquals(listOf(15 * 60L), sessions.recorded)

        vm.selectMode(TimerMode.BREAK)
        vm.start()
        clock.nowMillis += 5 * 60_000L + 1
        advanceTimeBy(1_500)
        assertEquals(1, sessions.recorded.size) // break length is not study time
    }

    @Test fun `pausing keeps the remaining time and reset restores the full length`() = runTest {
        val clock = FakeMonotonicClock(0)
        val vm = TimerViewModel(
            FakeSettingsRepository(UserSettings(focusMinutes = 25)), FakeStudySessionRepository(), clock, tickMillis = 1_000
        )
        vm.start()
        clock.nowMillis = 60_000
        vm.pause()
        assertFalse(vm.uiState.value.isRunning)
        assertEquals(24 * 60_000L, vm.uiState.value.remainingMillis)

        vm.reset()
        assertEquals(25 * 60_000L, vm.uiState.value.remainingMillis)
        assertEquals(0f, vm.uiState.value.progress, 0.0001f)
    }
}
