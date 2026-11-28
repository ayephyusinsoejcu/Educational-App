package au.edu.jcu.assessment.studyflow.domain.repository

import au.edu.jcu.assessment.studyflow.domain.logic.AdaptiveRecommendation
import au.edu.jcu.assessment.studyflow.domain.model.CalendarEvent
import au.edu.jcu.assessment.studyflow.domain.model.CompletedQuiz
import au.edu.jcu.assessment.studyflow.domain.model.Difficulty
import au.edu.jcu.assessment.studyflow.domain.model.LearningStatistics
import au.edu.jcu.assessment.studyflow.domain.model.LofiTrack
import au.edu.jcu.assessment.studyflow.domain.model.MotivationMessage
import au.edu.jcu.assessment.studyflow.domain.model.QuizConfig
import au.edu.jcu.assessment.studyflow.domain.model.QuizLoadResult
import au.edu.jcu.assessment.studyflow.domain.model.QuizResultDetail
import au.edu.jcu.assessment.studyflow.domain.model.QuizSessionSummary
import au.edu.jcu.assessment.studyflow.domain.model.RevisionCardWithQuestion
import au.edu.jcu.assessment.studyflow.domain.model.RevisionSummary
import au.edu.jcu.assessment.studyflow.domain.model.StatsPeriod
import au.edu.jcu.assessment.studyflow.domain.model.UserSettings
import kotlinx.coroutines.flow.Flow

/*
 * Repository INTERFACES live in the domain layer. ViewModels depend on these interfaces only,
 * so tests can pass in fakes and the UI never touches Room or Retrofit directly.
 */

interface QuizRepository {
    /** Downloads questions (and caches them), or falls back to saved questions when offline. */
    suspend fun loadQuestions(config: QuizConfig): QuizLoadResult

    /** Saves the session, every answer and any revision cards in ONE database transaction. Returns the session id. */
    suspend fun saveCompletedQuiz(quiz: CompletedQuiz): Long

    suspend fun getQuizResult(sessionId: Long): QuizResultDetail?
    fun observeHistory(): Flow<List<QuizSessionSummary>>
    fun observeSavedQuestionCount(categoryId: Int, difficulty: Difficulty): Flow<Int>
}

interface RevisionRepository {
    fun observeDueCards(): Flow<List<RevisionCardWithQuestion>>
    fun observeSummary(): Flow<RevisionSummary>

    /** [knewIt] = true for "I Know This", false for "Review Again". */
    suspend fun review(cardId: Long, knewIt: Boolean)
}

interface StatisticsRepository {
    fun observeStatistics(period: StatsPeriod): Flow<LearningStatistics>
    fun observeQuestionsAnsweredToday(): Flow<Int>
}

interface RecommendationRepository {
    fun observeRecommendation(): Flow<AdaptiveRecommendation>
}

interface SettingsRepository {
    val settings: Flow<UserSettings>
    suspend fun update(transform: (UserSettings) -> UserSettings)
}

interface CalendarRepository {
    suspend fun ensureSeeded()
    fun observeEvents(): Flow<List<CalendarEvent>>
    fun observeNextExam(): Flow<CalendarEvent?>
}

interface StudySessionRepository {
    suspend fun recordFocusSession(durationSeconds: Long)
}

interface LearningHistoryRepository {
    /** Deletes quiz sessions, answers, revision cards and focus sessions. Cached questions and settings stay. */
    suspend fun deleteAllLearningHistory()
}

interface MotivationRepository {
    suspend fun getDailyMessage(): MotivationMessage
}

sealed interface LofiLoadResult {
    data class Success(val tracks: List<LofiTrack>) : LofiLoadResult
    data object NotConfigured : LofiLoadResult
    data object NoTracks : LofiLoadResult
    data object NetworkError : LofiLoadResult
}

interface LofiRepository {
    suspend fun loadTracks(): LofiLoadResult
}
