package au.edu.jcu.assessment.studyflow.data.repository

import androidx.room.withTransaction
import au.edu.jcu.assessment.studyflow.data.local.StudyFlowDatabase
import au.edu.jcu.assessment.studyflow.data.local.entity.AnswerRecordEntity
import au.edu.jcu.assessment.studyflow.data.local.entity.QuizSessionEntity
import au.edu.jcu.assessment.studyflow.data.remote.QuestionFetchResult
import au.edu.jcu.assessment.studyflow.data.remote.QuizRemoteDataSource
import au.edu.jcu.assessment.studyflow.domain.logic.RevisionScheduler
import au.edu.jcu.assessment.studyflow.domain.model.AnsweredQuestion
import au.edu.jcu.assessment.studyflow.domain.model.CompletedQuiz
import au.edu.jcu.assessment.studyflow.domain.model.Difficulty
import au.edu.jcu.assessment.studyflow.domain.model.QuestionSource
import au.edu.jcu.assessment.studyflow.domain.model.QuizConfig
import au.edu.jcu.assessment.studyflow.domain.model.QuizLimits
import au.edu.jcu.assessment.studyflow.domain.model.QuizLoadFailure
import au.edu.jcu.assessment.studyflow.domain.model.QuizLoadResult
import au.edu.jcu.assessment.studyflow.domain.model.QuizResultDetail
import au.edu.jcu.assessment.studyflow.domain.model.QuizSessionSummary
import au.edu.jcu.assessment.studyflow.domain.repository.QuizRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate

/**
 * Single place that decides WHERE questions come from (network or Room) and keeps quiz results consistent.
 *
 * Offline-first behaviour:
 *   1. Try the network. On success, cache every question in Room.
 *   2. If the network fails (offline, rate limit, server error...), fall back to cached questions
 *      and tell the student why via [QuizLoadResult.Success.notice].
 *   3. If there are not enough cached questions either, return a [QuizLoadResult.Failure] with a clear message.
 */
class QuizRepositoryImpl(
    private val database: StudyFlowDatabase,
    private val remote: QuizRemoteDataSource,
    private val scheduler: RevisionScheduler,
    private val clock: Clock
) : QuizRepository {

    private val quizDao = database.quizDao()
    private val revisionDao = database.revisionDao()

    override suspend fun loadQuestions(config: QuizConfig): QuizLoadResult {
        if (config.practiseSavedOnly) {
            return fromCache(config, notice = null, whyNoCache = null)
        }
        val fetch = remote.fetchQuestions(config.subject.id, config.difficulty, config.questionCount)
        if (fetch is QuestionFetchResult.Success) {
            val now = clock.instant()
            quizDao.insertQuestions(fetch.questions.map { it.toEntity(now) })
            quizDao.trimCache(before = now.minus(CACHE_MAX_AGE))
            return QuizLoadResult.Success(fetch.questions.take(config.questionCount), QuestionSource.ONLINE)
        }
        val notice = when (fetch) {
            is QuestionFetchResult.NetworkError -> "You appear to be offline, so these are questions saved on this device."
            QuestionFetchResult.RateLimited -> "The question service is busy, so these are questions saved on this device."
            QuestionFetchResult.NoResults -> "The online service has too few questions for this choice, so these are saved questions."
            else -> "The online service is unavailable, so these are questions saved on this device."
        }
        return fromCache(config, notice, whyNoCache = fetch)
    }

    private suspend fun fromCache(
        config: QuizConfig,
        notice: String?,
        whyNoCache: QuestionFetchResult?
    ): QuizLoadResult {
        val available = quizDao.countCached(config.subject.id, config.difficulty)
        if (available < MIN_PLAYABLE_QUESTIONS) {
            return failureFor(whyNoCache, available)
        }
        val take = minOf(config.questionCount, available)
        val questions = quizDao.randomCached(config.subject.id, config.difficulty, take).map { it.toDomain() }
        val shortNotice = if (take < config.questionCount) {
            "Only $take saved questions are available for this choice, so this quiz is shorter."
        } else null
        return QuizLoadResult.Success(
            questions = questions,
            source = QuestionSource.SAVED,
            notice = listOfNotNull(notice, shortNotice).joinToString(" ").ifBlank { null }
        )
    }

    private fun failureFor(fetch: QuestionFetchResult?, available: Int): QuizLoadResult.Failure = when (fetch) {
        null -> QuizLoadResult.Failure(
            QuizLoadFailure.INSUFFICIENT_SAVED,
            if (available == 0) "No saved questions yet for this choice. Connect to the internet and play one online quiz first."
            else "Only $available saved question(s) for this choice. At least $MIN_PLAYABLE_QUESTIONS are needed to practise offline."
        )
        is QuestionFetchResult.NetworkError -> QuizLoadResult.Failure(
            QuizLoadFailure.NO_CONNECTION_AND_NO_SAVED,
            "No internet connection, and there are not enough saved questions for this choice yet."
        )
        QuestionFetchResult.RateLimited -> QuizLoadResult.Failure(
            QuizLoadFailure.RATE_LIMITED,
            "The question service allows one request every few seconds. Please wait a moment and try again."
        )
        QuestionFetchResult.NoResults -> QuizLoadResult.Failure(
            QuizLoadFailure.NOT_ENOUGH_QUESTIONS,
            "There are not enough questions available for this subject and difficulty. Try fewer questions or another level."
        )
        is QuestionFetchResult.ServerError -> QuizLoadResult.Failure(
            QuizLoadFailure.SERVER_ERROR,
            "The question service had a problem (code ${fetch.httpCode}). Please try again later."
        )
        else -> QuizLoadResult.Failure(
            QuizLoadFailure.INVALID_RESPONSE,
            "The question service sent an unexpected response. Please try again."
        )
    }

    /**
     * ONE transaction: the session, all its answers and the revision cards for missed questions are saved
     * together. If anything fails, nothing is written, so results and answer records can never disagree.
     */
    override suspend fun saveCompletedQuiz(quiz: CompletedQuiz): Long = database.withTransaction {
        val now = clock.instant()
        // Questions are normally cached already; this guarantees the foreign keys are satisfied (IGNORE = no duplicates).
        quizDao.insertQuestions(quiz.answers.map { it.question.toEntity(now) })

        val sessionId = quizDao.insertSession(
            QuizSessionEntity(
                categoryId = quiz.categoryId,
                categoryName = quiz.categoryName,
                difficulty = quiz.difficulty,
                completedAt = quiz.completedAt,
                durationSeconds = quiz.durationSeconds
            )
        )
        quizDao.insertAnswers(
            quiz.answers.map {
                AnswerRecordEntity(
                    quizSessionId = sessionId,
                    questionId = it.question.id,
                    selectedAnswer = it.selectedAnswer,
                    isCorrect = it.isCorrect
                )
            }
        )

        val missedIds = quiz.answers.filter { !it.isCorrect }.map { it.question.id }.distinct()
        if (missedIds.isNotEmpty()) {
            val today = LocalDate.now(clock)
            val existing = revisionDao.getByQuestionIds(missedIds).associateBy { it.questionId }
            revisionDao.upsert(
                missedIds.map { id -> scheduler.newOrReset(existing[id]?.toDomain(), id, today).toEntity() }
            )
        }
        sessionId
    }

    override suspend fun getQuizResult(sessionId: Long): QuizResultDetail? {
        val summary = quizDao.getSessionSummary(sessionId)?.toDomain() ?: return null
        val records = quizDao.getAnswers(sessionId)
        val questions = quizDao.getQuestionsByIds(records.map { it.questionId }).associateBy { it.id }
        val answers = records.mapNotNull { record ->
            questions[record.questionId]?.let {
                AnsweredQuestion(it.toDomain(), record.selectedAnswer, record.isCorrect)
            }
        }
        return QuizResultDetail(summary, answers)
    }

    override fun observeHistory(): Flow<List<QuizSessionSummary>> =
        quizDao.observeHistory().map { rows -> rows.map { it.toDomain() } }

    override fun observeSavedQuestionCount(categoryId: Int, difficulty: Difficulty): Flow<Int> =
        quizDao.observeCachedCount(categoryId, difficulty)

    companion object {
        private const val MIN_PLAYABLE_QUESTIONS = QuizLimits.MIN_PLAYABLE_QUESTIONS
        private val CACHE_MAX_AGE: Duration = Duration.ofDays(90)
    }
}
