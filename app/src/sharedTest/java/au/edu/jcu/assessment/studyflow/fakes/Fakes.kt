package au.edu.jcu.assessment.studyflow.fakes

import au.edu.jcu.assessment.studyflow.di.AppContainer
import au.edu.jcu.assessment.studyflow.domain.logic.AdaptiveRecommendation
import au.edu.jcu.assessment.studyflow.domain.logic.DifficultyAdvice
import au.edu.jcu.assessment.studyflow.domain.logic.RecommendationBasis
import au.edu.jcu.assessment.studyflow.domain.model.CalendarEvent
import au.edu.jcu.assessment.studyflow.domain.model.CompletedQuiz
import au.edu.jcu.assessment.studyflow.domain.model.Difficulty
import au.edu.jcu.assessment.studyflow.domain.model.LearningStatistics
import au.edu.jcu.assessment.studyflow.domain.model.MotivationMessage
import au.edu.jcu.assessment.studyflow.domain.model.QuestionSource
import au.edu.jcu.assessment.studyflow.domain.model.QuizConfig
import au.edu.jcu.assessment.studyflow.domain.model.QuizLoadResult
import au.edu.jcu.assessment.studyflow.domain.model.QuizResultDetail
import au.edu.jcu.assessment.studyflow.domain.model.QuizSessionSummary
import au.edu.jcu.assessment.studyflow.domain.model.RevisionCardWithQuestion
import au.edu.jcu.assessment.studyflow.domain.model.RevisionSummary
import au.edu.jcu.assessment.studyflow.domain.model.StatsPeriod
import au.edu.jcu.assessment.studyflow.domain.model.Subjects
import au.edu.jcu.assessment.studyflow.domain.model.UserSettings
import au.edu.jcu.assessment.studyflow.domain.repository.CalendarRepository
import au.edu.jcu.assessment.studyflow.domain.repository.LearningHistoryRepository
import au.edu.jcu.assessment.studyflow.domain.repository.LofiPlayerController
import au.edu.jcu.assessment.studyflow.domain.repository.LofiPlayerState
import au.edu.jcu.assessment.studyflow.domain.repository.MotivationRepository
import au.edu.jcu.assessment.studyflow.domain.repository.QuizRepository
import au.edu.jcu.assessment.studyflow.domain.repository.RecommendationRepository
import au.edu.jcu.assessment.studyflow.domain.repository.RevisionRepository
import au.edu.jcu.assessment.studyflow.domain.repository.SettingsRepository
import au.edu.jcu.assessment.studyflow.domain.repository.StatisticsRepository
import au.edu.jcu.assessment.studyflow.domain.repository.StudySessionRepository
import au.edu.jcu.assessment.studyflow.domain.time.MonotonicClock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.rules.TestWatcher
import org.junit.runner.Description
import java.io.IOException
import java.time.Clock
import java.time.Instant
import java.time.ZoneId

class FakeMonotonicClock(var nowMillis: Long = 0L) : MonotonicClock {
    override fun elapsedRealtimeMillis(): Long = nowMillis
}

class FakeSettingsRepository(initial: UserSettings = UserSettings()) : SettingsRepository {
    val state = MutableStateFlow(initial)
    override val settings: Flow<UserSettings> = state
    override suspend fun update(transform: (UserSettings) -> UserSettings) {
        state.value = transform(state.value)
    }
}

class FakeQuizRepository : QuizRepository {
    var loadResult: QuizLoadResult = QuizLoadResult.Success(TestData.threeQuestions, QuestionSource.ONLINE)
    var saveFails = false
    var loadCalls = 0
    val saved = mutableListOf<CompletedQuiz>()
    val history = MutableStateFlow<List<QuizSessionSummary>>(emptyList())
    var savedQuestionCount = 0

    override suspend fun loadQuestions(config: QuizConfig): QuizLoadResult {
        loadCalls++
        return loadResult
    }

    override suspend fun saveCompletedQuiz(quiz: CompletedQuiz): Long {
        if (saveFails) throw IOException("simulated database failure")
        saved += quiz
        return saved.size.toLong()
    }

    override suspend fun getQuizResult(sessionId: Long): QuizResultDetail? {
        val quiz = saved.getOrNull((sessionId - 1).toInt()) ?: return null
        val summary = QuizSessionSummary(
            id = sessionId, categoryId = quiz.categoryId, categoryName = quiz.categoryName, difficulty = quiz.difficulty,
            completedAt = quiz.completedAt, durationSeconds = quiz.durationSeconds,
            totalQuestions = quiz.answers.size, correctAnswers = quiz.answers.count { it.isCorrect }
        )
        return QuizResultDetail(summary, quiz.answers)
    }

    override fun observeHistory(): Flow<List<QuizSessionSummary>> = history
    override fun observeSavedQuestionCount(categoryId: Int, difficulty: Difficulty): Flow<Int> = flowOf(savedQuestionCount)
}

class FakeRevisionRepository : RevisionRepository {
    val due = MutableStateFlow<List<RevisionCardWithQuestion>>(emptyList())
    val summary = MutableStateFlow(RevisionSummary(0, 0, 0, 0))
    val reviews = mutableListOf<Pair<Long, Boolean>>()
    override fun observeDueCards(): Flow<List<RevisionCardWithQuestion>> = due
    override fun observeSummary(): Flow<RevisionSummary> = summary
    override suspend fun review(cardId: Long, knewIt: Boolean) {
        reviews += cardId to knewIt
    }
}

fun emptyStatistics(period: StatsPeriod = StatsPeriod.WEEK) = LearningStatistics(
    period = period, completedQuizzes = 0, totalAnswered = 0, correctAnswers = 0, incorrectAnswers = 0,
    accuracyPercent = null, averageScorePercent = null, studySeconds = 0, weeklyActivity = emptyList(),
    subjects = emptyList(), strongestSubject = null, weakestSubject = null, recentQuizzes = emptyList(),
    flashcardsReviewed = 0, flashcardsMastered = 0
)

class FakeStatisticsRepository : StatisticsRepository {
    var statistics: LearningStatistics = emptyStatistics()
    var answeredToday = MutableStateFlow(0)
    override fun observeStatistics(period: StatsPeriod): Flow<LearningStatistics> = flowOf(statistics.copy(period = period))
    override fun observeQuestionsAnsweredToday(): Flow<Int> = answeredToday
}

class FakeRecommendationRepository : RecommendationRepository {
    private val intro = DifficultyAdvice(
        Difficulty.MEDIUM, RecommendationBasis.INTRODUCTORY, 0, null,
        "Medium is a neutral place to start."
    )
    val recommendation = MutableStateFlow(
        AdaptiveRecommendation(
            overall = intro,
            perSubject = emptyMap(),
            suggestedSubject = Subjects.InformationTechnology,
            subjectExplanation = "Try Information Technology to build up your history.",
            needsExtraRevision = false
        )
    )
    override fun observeRecommendation(): Flow<AdaptiveRecommendation> = recommendation
}

class FakeCalendarRepository : CalendarRepository {
    val events = MutableStateFlow<List<CalendarEvent>>(emptyList())
    val nextExam = MutableStateFlow<CalendarEvent?>(null)
    override suspend fun ensureSeeded() = Unit
    override fun observeEvents(): Flow<List<CalendarEvent>> = events
    override fun observeNextExam(): Flow<CalendarEvent?> = nextExam
}

class FakeStudySessionRepository : StudySessionRepository {
    val recorded = mutableListOf<Long>()
    override suspend fun recordFocusSession(durationSeconds: Long) {
        recorded += durationSeconds
    }
}

class FakeLearningHistoryRepository : LearningHistoryRepository {
    var deleteCalls = 0
    override suspend fun deleteAllLearningHistory() {
        deleteCalls++
    }
}

class FakeMotivationRepository : MotivationRepository {
    override suspend fun getDailyMessage() = MotivationMessage("Small steps count.", "Test Author", isOnline = true)
}

class FakeLofiPlayerController : LofiPlayerController {
    private val _state = MutableStateFlow(LofiPlayerState())
    override val state: StateFlow<LofiPlayerState> = _state
    override fun loadPlaylist() = Unit
    override fun togglePlayPause() = Unit
    override fun next() = Unit
    override fun previous() = Unit
    override fun pause() = Unit
    override fun onAppBackgrounded() = Unit
}

/** The same shape as the real container, filled with fakes: UI tests never touch Room or the internet. */
class FakeAppContainer(
    override val clock: Clock = Clock.fixed(Instant.parse("2026-11-27T02:00:00Z"), ZoneId.of("Asia/Singapore")),
    override val monotonicClock: FakeMonotonicClock = FakeMonotonicClock(),
    override val settingsRepository: FakeSettingsRepository = FakeSettingsRepository(),
    override val quizRepository: FakeQuizRepository = FakeQuizRepository(),
    override val revisionRepository: FakeRevisionRepository = FakeRevisionRepository(),
    override val statisticsRepository: FakeStatisticsRepository = FakeStatisticsRepository(),
    override val recommendationRepository: FakeRecommendationRepository = FakeRecommendationRepository(),
    override val calendarRepository: FakeCalendarRepository = FakeCalendarRepository(),
    override val studySessionRepository: FakeStudySessionRepository = FakeStudySessionRepository(),
    override val learningHistoryRepository: FakeLearningHistoryRepository = FakeLearningHistoryRepository(),
    override val motivationRepository: FakeMotivationRepository = FakeMotivationRepository(),
    override val lofiPlayerController: FakeLofiPlayerController = FakeLofiPlayerController()
) : AppContainer

/** Replaces Dispatchers.Main for ViewModel tests (viewModelScope uses it). */
@OptIn(ExperimentalCoroutinesApi::class)
class MainDispatcherRule(
    private val dispatcher: TestDispatcher = UnconfinedTestDispatcher()
) : TestWatcher() {
    override fun starting(description: Description) {
        Dispatchers.setMain(dispatcher)
    }

    override fun finished(description: Description) {
        Dispatchers.resetMain()
    }
}
