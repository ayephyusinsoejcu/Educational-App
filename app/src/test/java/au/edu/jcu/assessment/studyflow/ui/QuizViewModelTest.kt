package au.edu.jcu.assessment.studyflow.ui

import au.edu.jcu.assessment.studyflow.domain.model.Difficulty
import au.edu.jcu.assessment.studyflow.domain.model.QuestionSource
import au.edu.jcu.assessment.studyflow.domain.model.QuizConfig
import au.edu.jcu.assessment.studyflow.domain.model.QuizLoadFailure
import au.edu.jcu.assessment.studyflow.domain.model.QuizLoadResult
import au.edu.jcu.assessment.studyflow.domain.model.Subjects
import au.edu.jcu.assessment.studyflow.domain.model.UserSettings
import au.edu.jcu.assessment.studyflow.fakes.FakeMonotonicClock
import au.edu.jcu.assessment.studyflow.fakes.FakeQuizRepository
import au.edu.jcu.assessment.studyflow.fakes.FakeSettingsRepository
import au.edu.jcu.assessment.studyflow.fakes.MainDispatcherRule
import au.edu.jcu.assessment.studyflow.fakes.TestData
import au.edu.jcu.assessment.studyflow.ui.quiz.QuizPhase
import au.edu.jcu.assessment.studyflow.ui.quiz.QuizViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlin.random.Random

class QuizViewModelTest {

    @get:Rule val mainRule = MainDispatcherRule()

    private val repository = FakeQuizRepository()
    private val settings = FakeSettingsRepository()
    private val clock = FakeMonotonicClock(nowMillis = 10_000)
    private val config = QuizConfig(Subjects.InformationTechnology, Difficulty.EASY, questionCount = 3)

    private fun viewModel() = QuizViewModel(
        config = config,
        quizRepository = repository,
        settingsRepository = settings,
        clock = Clock.fixed(Instant.parse("2026-11-27T02:00:00Z"), ZoneOffset.UTC),
        monotonicClock = clock,
        random = Random(42),
        enableTimerTicks = false
    )

    private fun QuizViewModel.answerCorrectly() = selectAnswer(uiState.value.question!!.correctAnswer)
    private fun QuizViewModel.answerWrongly() =
        selectAnswer(uiState.value.question!!.incorrectAnswers.first())

    // ---------- loading ----------

    @Test fun `loads questions and shows the first one`() {
        val vm = viewModel()
        val state = vm.uiState.value
        assertEquals(QuizPhase.ACTIVE, state.phase)
        assertEquals(QuestionSource.ONLINE, state.source)
        assertEquals(3, state.totalQuestions)
        assertEquals(0, state.currentIndex)
        assertEquals(TestData.threeQuestions[0], state.question)
        assertEquals(4, state.options.size)
        assertTrue(state.options.contains(state.question!!.correctAnswer))
        assertFalse(state.isAnswerLocked)
    }

    @Test fun `options keep the same order after answering`() {
        val vm = viewModel()
        val before = vm.uiState.value.options
        vm.answerCorrectly()
        assertEquals(before, vm.uiState.value.options)
    }

    @Test fun `saved questions pass their notice through`() {
        repository.loadResult = QuizLoadResult.Success(TestData.threeQuestions, QuestionSource.SAVED, "You appear to be offline")
        val state = viewModel().uiState.value
        assertEquals(QuestionSource.SAVED, state.source)
        assertEquals("You appear to be offline", state.notice)
    }

    @Test fun `timer visibility follows the setting`() {
        settings.state.value = UserSettings(showQuizTimer = false)
        assertFalse(viewModel().uiState.value.showTimer)
    }

    @Test fun `a failed load shows the message and retry can recover`() {
        repository.loadResult = QuizLoadResult.Failure(QuizLoadFailure.RATE_LIMITED, "Please wait a moment")
        val vm = viewModel()
        assertEquals(QuizPhase.ERROR, vm.uiState.value.phase)
        assertEquals("Please wait a moment", vm.uiState.value.message)
        assertFalse(vm.uiState.value.needsExitConfirmation)

        repository.loadResult = QuizLoadResult.Success(TestData.threeQuestions, QuestionSource.ONLINE)
        vm.retryLoad()
        assertEquals(QuizPhase.ACTIVE, vm.uiState.value.phase)
        assertEquals(2, repository.loadCalls)
    }

    @Test fun `an empty question list is an error not a crash`() {
        repository.loadResult = QuizLoadResult.Success(emptyList(), QuestionSource.ONLINE)
        assertEquals(QuizPhase.ERROR, viewModel().uiState.value.phase)
    }

    // ---------- answering ----------

    @Test fun `a correct answer is locked and scored`() {
        val vm = viewModel()
        vm.answerCorrectly()
        val s = vm.uiState.value
        assertTrue(s.isAnswerLocked)
        assertEquals(true, s.isSelectionCorrect)
        assertEquals(1, s.correctCount)
    }

    @Test fun `a wrong answer is locked and not scored`() {
        val vm = viewModel()
        vm.answerWrongly()
        val s = vm.uiState.value
        assertTrue(s.isAnswerLocked)
        assertEquals(false, s.isSelectionCorrect)
        assertEquals(0, s.correctCount)
    }

    @Test fun `an answer cannot be submitted twice`() {
        val vm = viewModel()
        val question = vm.uiState.value.question!!
        vm.selectAnswer(question.correctAnswer)
        vm.selectAnswer(question.incorrectAnswers.first()) // ignored
        vm.selectAnswer(question.correctAnswer)            // ignored: must not score twice
        val s = vm.uiState.value
        assertEquals(question.correctAnswer, s.selectedAnswer)
        assertEquals(1, s.correctCount)
    }

    @Test fun `an answer that is not one of the options is ignored`() {
        val vm = viewModel()
        vm.selectAnswer("not an option")
        assertFalse(vm.uiState.value.isAnswerLocked)
        assertNull(vm.uiState.value.selectedAnswer)
    }

    @Test fun `next does nothing until the question has been answered`() {
        val vm = viewModel()
        vm.next()
        assertEquals(0, vm.uiState.value.currentIndex)
    }

    @Test fun `next moves on and unlocks the following question`() {
        val vm = viewModel()
        vm.answerCorrectly()
        vm.next()
        val s = vm.uiState.value
        assertEquals(1, s.currentIndex)
        assertEquals(TestData.threeQuestions[1], s.question)
        assertFalse(s.isAnswerLocked)
        assertNull(s.selectedAnswer)
        assertEquals(1, s.correctCount) // score carried over
    }

    @Test fun `only the last question reports isLastQuestion`() {
        val vm = viewModel()
        assertFalse(vm.uiState.value.isLastQuestion)
        vm.answerCorrectly(); vm.next()
        vm.answerCorrectly(); vm.next()
        assertTrue(vm.uiState.value.isLastQuestion)
    }

    // ---------- finishing and saving ----------

    @Test fun `finishing saves every answer with the correct score and duration`() {
        val vm = viewModel()
        vm.answerCorrectly(); vm.next()   // Q1 correct
        vm.answerWrongly(); vm.next()     // Q2 wrong
        clock.nowMillis = 85_000          // 75 seconds after the quiz started
        vm.answerCorrectly(); vm.next()   // Q3 correct -> finish

        val s = vm.uiState.value
        assertEquals(QuizPhase.FINISHED, s.phase)
        assertEquals(1L, s.savedSessionId)

        val saved = repository.saved.single()
        assertEquals(3, saved.answers.size)
        assertEquals(2, saved.answers.count { it.isCorrect })
        assertEquals(listOf(true, false, true), saved.answers.map { it.isCorrect })
        assertEquals(75L, saved.durationSeconds)
        assertEquals(Subjects.InformationTechnology.id, saved.categoryId)
        assertEquals(Difficulty.EASY, saved.difficulty)
    }

    @Test fun `the quiz is saved exactly once even if next is pressed repeatedly`() {
        val vm = viewModel()
        repeat(2) { vm.answerCorrectly(); vm.next() }
        vm.answerCorrectly()
        repeat(5) { vm.next() }
        assertEquals(1, repository.saved.size)
    }

    @Test fun `a failed save can be retried without losing answers`() {
        repository.saveFails = true
        val vm = viewModel()
        repeat(3) { vm.answerCorrectly(); vm.next() }
        assertEquals(QuizPhase.SAVE_ERROR, vm.uiState.value.phase)
        assertTrue(vm.uiState.value.needsExitConfirmation)
        assertTrue(repository.saved.isEmpty())

        repository.saveFails = false
        vm.retrySave()
        assertEquals(QuizPhase.FINISHED, vm.uiState.value.phase)
        assertEquals(1, repository.saved.size)
        assertEquals(3, repository.saved.single().answers.size)
    }

    @Test fun `retry save is ignored when nothing failed`() {
        val vm = viewModel()
        vm.retrySave()
        assertEquals(QuizPhase.ACTIVE, vm.uiState.value.phase)
        assertTrue(repository.saved.isEmpty())
    }

    @Test fun `answers are ignored once the quiz has finished`() {
        val vm = viewModel()
        repeat(3) { vm.answerCorrectly(); vm.next() }
        val before = vm.uiState.value
        vm.selectAnswer("Kotlin")
        assertEquals(before, vm.uiState.value)
    }

    @Test fun `leaving an active quiz needs confirmation but a finished one does not`() {
        val vm = viewModel()
        assertTrue(vm.uiState.value.needsExitConfirmation)
        repeat(3) { vm.answerCorrectly(); vm.next() }
        assertFalse(vm.uiState.value.needsExitConfirmation)
    }
}
