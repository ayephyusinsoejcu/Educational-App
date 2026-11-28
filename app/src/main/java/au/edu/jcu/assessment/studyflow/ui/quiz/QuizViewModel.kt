package au.edu.jcu.assessment.studyflow.ui.quiz

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import au.edu.jcu.assessment.studyflow.domain.logic.QuizScorer
import au.edu.jcu.assessment.studyflow.domain.model.AnsweredQuestion
import au.edu.jcu.assessment.studyflow.domain.model.CompletedQuiz
import au.edu.jcu.assessment.studyflow.domain.model.Question
import au.edu.jcu.assessment.studyflow.domain.model.QuestionSource
import au.edu.jcu.assessment.studyflow.domain.model.QuizConfig
import au.edu.jcu.assessment.studyflow.domain.model.QuizLoadResult
import au.edu.jcu.assessment.studyflow.domain.repository.QuizRepository
import au.edu.jcu.assessment.studyflow.domain.repository.SettingsRepository
import au.edu.jcu.assessment.studyflow.domain.time.MonotonicClock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.Clock
import kotlin.random.Random

enum class QuizPhase { LOADING, ERROR, ACTIVE, SAVING, SAVE_ERROR, FINISHED }

data class QuizUiState(
    val phase: QuizPhase = QuizPhase.LOADING,
    /** Error text for ERROR / SAVE_ERROR. */
    val message: String? = null,
    /** Friendly explanation such as "You are offline, using saved questions". */
    val notice: String? = null,
    val source: QuestionSource? = null,
    val currentIndex: Int = 0,
    val totalQuestions: Int = 0,
    val question: Question? = null,
    val options: List<String> = emptyList(),
    val selectedAnswer: String? = null,
    /** Becomes true on the first tap, so an answer can never be submitted twice. */
    val isAnswerLocked: Boolean = false,
    val correctCount: Int = 0,
    val elapsedSeconds: Long = 0,
    val showTimer: Boolean = true,
    val savedSessionId: Long? = null
) {
    val isLastQuestion: Boolean get() = totalQuestions > 0 && currentIndex == totalQuestions - 1
    val isSelectionCorrect: Boolean?
        get() = if (!isAnswerLocked || question == null || selectedAnswer == null) null
        else QuizScorer.isCorrect(question, selectedAnswer)

    /** Leaving now would throw away progress, so the UI must ask first. */
    val needsExitConfirmation: Boolean get() = phase == QuizPhase.ACTIVE || phase == QuizPhase.SAVE_ERROR
}

/**
 * Runs one quiz: loads questions, tracks the current question, locks answers, scores and saves.
 * All state is one immutable [QuizUiState] updated with `update {}`, so each change is atomic.
 */
class QuizViewModel(
    private val config: QuizConfig,
    private val quizRepository: QuizRepository,
    private val settingsRepository: SettingsRepository,
    private val clock: Clock,
    private val monotonicClock: MonotonicClock,
    private val random: Random = Random.Default,
    private val enableTimerTicks: Boolean = true
) : ViewModel() {

    private val _uiState = MutableStateFlow(QuizUiState())
    val uiState: StateFlow<QuizUiState> = _uiState.asStateFlow()

    private var questions: List<Question> = emptyList()
    private var optionLists: List<List<String>> = emptyList()
    private val answers = mutableListOf<AnsweredQuestion>()
    private var startedAtMillis = 0L
    private var pendingQuiz: CompletedQuiz? = null
    private var loadJob: Job? = null
    private var tickJob: Job? = null

    init {
        load()
    }

    fun retryLoad() = load()

    private fun load() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _uiState.update { QuizUiState(phase = QuizPhase.LOADING) }
            when (val result = quizRepository.loadQuestions(config)) {
                is QuizLoadResult.Success ->
                    if (result.questions.isEmpty()) {
                        _uiState.update { it.copy(phase = QuizPhase.ERROR, message = "No questions were returned. Please try again.") }
                    } else {
                        begin(result)
                    }
                is QuizLoadResult.Failure ->
                    _uiState.update { it.copy(phase = QuizPhase.ERROR, message = result.message) }
            }
        }
    }

    private suspend fun begin(result: QuizLoadResult.Success) {
        val showTimer = settingsRepository.settings.first().showQuizTimer
        questions = result.questions
        // Options are shuffled ONCE per question, so they never reorder when the screen recomposes.
        optionLists = questions.map { it.shuffledAnswers(random) }
        answers.clear()
        startedAtMillis = monotonicClock.elapsedRealtimeMillis()
        _uiState.value = QuizUiState(
            phase = QuizPhase.ACTIVE,
            notice = result.notice,
            source = result.source,
            currentIndex = 0,
            totalQuestions = questions.size,
            question = questions[0],
            options = optionLists[0],
            showTimer = showTimer
        )
        if (showTimer && enableTimerTicks) startTicker()
    }

    private fun startTicker() {
        tickJob?.cancel()
        tickJob = viewModelScope.launch {
            while (isActive && _uiState.value.phase == QuizPhase.ACTIVE) {
                delay(1_000)
                val seconds = (monotonicClock.elapsedRealtimeMillis() - startedAtMillis) / 1_000
                _uiState.update { if (it.phase == QuizPhase.ACTIVE) it.copy(elapsedSeconds = seconds) else it }
            }
        }
    }

    /** First tap wins. Later taps on the same question are ignored. */
    fun selectAnswer(answer: String) {
        var accepted: AnsweredQuestion? = null
        _uiState.update { state ->
            val question = state.question
            if (state.phase != QuizPhase.ACTIVE || state.isAnswerLocked || question == null || answer !in state.options) {
                state
            } else {
                val correct = QuizScorer.isCorrect(question, answer)
                accepted = AnsweredQuestion(question, answer, correct)
                state.copy(
                    selectedAnswer = answer,
                    isAnswerLocked = true,
                    correctCount = state.correctCount + if (correct) 1 else 0
                )
            }
        }
        accepted?.let { answers += it }
    }

    /** "Next" or "See results". Only works after the current question has been answered. */
    fun next() {
        val state = _uiState.value
        if (state.phase != QuizPhase.ACTIVE || !state.isAnswerLocked) return
        if (state.isLastQuestion) {
            finish()
        } else {
            val index = state.currentIndex + 1
            _uiState.update {
                it.copy(
                    currentIndex = index,
                    question = questions[index],
                    options = optionLists[index],
                    selectedAnswer = null,
                    isAnswerLocked = false
                )
            }
        }
    }

    private fun finish() {
        if (_uiState.value.phase != QuizPhase.ACTIVE) return
        tickJob?.cancel()
        val durationSeconds = ((monotonicClock.elapsedRealtimeMillis() - startedAtMillis) / 1_000).coerceAtLeast(0)
        pendingQuiz = CompletedQuiz(
            categoryId = config.subject.id,
            categoryName = config.subject.name,
            difficulty = config.difficulty,
            completedAt = clock.instant(),
            durationSeconds = durationSeconds,
            answers = answers.toList()
        )
        _uiState.update { it.copy(phase = QuizPhase.SAVING, elapsedSeconds = durationSeconds) }
        save()
    }

    fun retrySave() {
        if (_uiState.value.phase != QuizPhase.SAVE_ERROR) return
        _uiState.update { it.copy(phase = QuizPhase.SAVING, message = null) }
        save()
    }

    private fun save() {
        val quiz = pendingQuiz ?: return
        viewModelScope.launch {
            try {
                val sessionId = quizRepository.saveCompletedQuiz(quiz)
                _uiState.update { it.copy(phase = QuizPhase.FINISHED, savedSessionId = sessionId) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(phase = QuizPhase.SAVE_ERROR, message = "Your results could not be saved on this device. Please try again.")
                }
            }
        }
    }
}
