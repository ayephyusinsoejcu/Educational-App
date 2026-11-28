package au.edu.jcu.assessment.studyflow.data.repository

import androidx.room.withTransaction
import au.edu.jcu.assessment.studyflow.BuildConfig
import au.edu.jcu.assessment.studyflow.data.local.CalendarSeed
import au.edu.jcu.assessment.studyflow.data.local.StudyFlowDatabase
import au.edu.jcu.assessment.studyflow.data.local.entity.StudySessionEntity
import au.edu.jcu.assessment.studyflow.data.remote.JamendoApi
import au.edu.jcu.assessment.studyflow.data.remote.QuoteApi
import au.edu.jcu.assessment.studyflow.data.remote.toDomain
import au.edu.jcu.assessment.studyflow.domain.logic.AdaptiveRecommendation
import au.edu.jcu.assessment.studyflow.domain.logic.AnswerOutcome
import au.edu.jcu.assessment.studyflow.domain.logic.DifficultyRecommender
import au.edu.jcu.assessment.studyflow.domain.logic.RawStatistics
import au.edu.jcu.assessment.studyflow.domain.logic.RevisionScheduler
import au.edu.jcu.assessment.studyflow.domain.logic.StatisticsCalculator
import au.edu.jcu.assessment.studyflow.domain.model.CalendarEvent
import au.edu.jcu.assessment.studyflow.domain.model.CalendarEventType
import au.edu.jcu.assessment.studyflow.domain.model.LearningStatistics
import au.edu.jcu.assessment.studyflow.domain.model.LofiTrack
import au.edu.jcu.assessment.studyflow.domain.model.MotivationMessage
import au.edu.jcu.assessment.studyflow.domain.model.RevisionCardWithQuestion
import au.edu.jcu.assessment.studyflow.domain.model.RevisionStatus
import au.edu.jcu.assessment.studyflow.domain.model.RevisionSummary
import au.edu.jcu.assessment.studyflow.domain.model.StatsPeriod
import au.edu.jcu.assessment.studyflow.domain.model.SubjectAccuracy
import au.edu.jcu.assessment.studyflow.domain.model.Subjects
import au.edu.jcu.assessment.studyflow.domain.repository.CalendarRepository
import au.edu.jcu.assessment.studyflow.domain.repository.LearningHistoryRepository
import au.edu.jcu.assessment.studyflow.domain.repository.LofiLoadResult
import au.edu.jcu.assessment.studyflow.domain.repository.LofiRepository
import au.edu.jcu.assessment.studyflow.domain.repository.MotivationRepository
import au.edu.jcu.assessment.studyflow.domain.repository.RecommendationRepository
import au.edu.jcu.assessment.studyflow.domain.repository.RevisionRepository
import au.edu.jcu.assessment.studyflow.domain.repository.StatisticsRepository
import au.edu.jcu.assessment.studyflow.domain.repository.StudySessionRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.io.IOException
import java.time.Clock
import java.time.Instant
import java.time.LocalDate

// ---------------------------------------------------------------- Revision

class RevisionRepositoryImpl(
    private val database: StudyFlowDatabase,
    private val scheduler: RevisionScheduler,
    private val clock: Clock
) : RevisionRepository {
    private val dao = database.revisionDao()

    override fun observeDueCards(): Flow<List<RevisionCardWithQuestion>> =
        dao.observeDue(LocalDate.now(clock), RevisionStatus.LEARNING).map { rows -> rows.map { it.toDomain() } }

    override fun observeSummary(): Flow<RevisionSummary> {
        val today = LocalDate.now(clock)
        return combine(
            dao.observeDueCount(today, RevisionStatus.LEARNING),
            dao.observeReviewedOn(today),
            dao.observeTotalCount(),
            dao.observeStatusCount(RevisionStatus.MASTERED)
        ) { due, reviewed, total, mastered -> RevisionSummary(due, reviewed, total, mastered) }
    }

    override suspend fun review(cardId: Long, knewIt: Boolean) {
        database.withTransaction {
            val card = dao.getById(cardId)?.toDomain() ?: return@withTransaction
            val today = LocalDate.now(clock)
            val updated = if (knewIt) scheduler.knowThis(card, today) else scheduler.reviewAgain(card, today)
            dao.update(updated.toEntity())
        }
    }
}

// ---------------------------------------------------------------- Statistics

class StatisticsRepositoryImpl(
    database: StudyFlowDatabase,
    private val clock: Clock
) : StatisticsRepository {
    private val statsDao = database.statisticsDao()
    private val studyDao = database.studySessionDao()
    private val revisionDao = database.revisionDao()

    override fun observeStatistics(period: StatsPeriod): Flow<LearningStatistics> {
        val today = LocalDate.now(clock)
        val zone = clock.zone
        val since: Instant = when (period) {
            StatsPeriod.WEEK -> today.minusDays(6).atStartOfDay(zone).toInstant()
            StatsPeriod.MONTH -> today.minusDays(29).atStartOfDay(zone).toInstant()
            StatsPeriod.ALL -> Instant.EPOCH
        }
        val sinceDate: LocalDate = if (period == StatsPeriod.ALL) LocalDate.EPOCH else since.atZone(zone).toLocalDate()

        // First combine the quiz numbers, then add study time and flashcards.
        val quizFlow = combine(
            statsDao.observeTotals(since),
            statsDao.observeSubjectTotals(since),
            statsDao.observeSessionsSince(since)
        ) { totals, subjects, sessions -> Triple(totals, subjects, sessions) }

        return combine(
            quizFlow,
            studyDao.observeTotalSeconds(since),
            revisionDao.observeReviewedSince(sinceDate),
            revisionDao.observeStatusCount(RevisionStatus.MASTERED)
        ) { (totals, subjects, sessions), studySeconds, reviewed, mastered ->
            StatisticsCalculator.build(
                raw = RawStatistics(
                    totalAnswered = totals.answered,
                    correctAnswers = totals.correct,
                    sessions = sessions.map { it.toDomain() },
                    subjectTotals = subjects.map { SubjectAccuracy(it.categoryId, it.categoryName, it.answered, it.correct) },
                    studySeconds = studySeconds,
                    flashcardsReviewed = reviewed,
                    flashcardsMastered = mastered
                ),
                period = period,
                today = today,
                zone = zone
            )
        }
    }

    override fun observeQuestionsAnsweredToday(): Flow<Int> {
        val today = LocalDate.now(clock)
        val start = today.atStartOfDay(clock.zone).toInstant()
        val end = today.plusDays(1).atStartOfDay(clock.zone).toInstant()
        return statsDao.observeAnsweredBetween(start, end)
    }
}

// ---------------------------------------------------------------- Adaptive recommendation

class RecommendationRepositoryImpl(
    database: StudyFlowDatabase,
    private val recommender: DifficultyRecommender
) : RecommendationRepository {
    private val quizDao = database.quizDao()

    override fun observeRecommendation(): Flow<AdaptiveRecommendation> =
        quizDao.observeRecentOutcomes(DifficultyRecommender.RECENT_WINDOW).map { rows ->
            recommender.recommend(
                outcomes = rows.map { AnswerOutcome(it.categoryId, it.isCorrect, it.answeredAt) },
                subjects = Subjects.all
            )
        }
}

// ---------------------------------------------------------------- Calendar, study sessions, history

class CalendarRepositoryImpl(
    database: StudyFlowDatabase,
    private val clock: Clock
) : CalendarRepository {
    private val dao = database.calendarDao()

    override suspend fun ensureSeeded() {
        if (dao.count() == 0) dao.insertAll(CalendarSeed.events)
    }

    override fun observeEvents(): Flow<List<CalendarEvent>> =
        dao.observeAll().map { rows -> rows.map { it.toDomain() } }

    override fun observeNextExam(): Flow<CalendarEvent?> =
        dao.observeNext(LocalDate.now(clock), CalendarEventType.EXAM).map { it?.toDomain() }
}

class StudySessionRepositoryImpl(
    database: StudyFlowDatabase,
    private val clock: Clock
) : StudySessionRepository {
    private val dao = database.studySessionDao()

    override suspend fun recordFocusSession(durationSeconds: Long) {
        if (durationSeconds <= 0) return
        dao.insert(StudySessionEntity(durationSeconds = durationSeconds, completedAt = clock.instant()))
    }
}

class LearningHistoryRepositoryImpl(database: StudyFlowDatabase) : LearningHistoryRepository {
    private val dao = database.learningHistoryDao()
    override suspend fun deleteAllLearningHistory() = dao.deleteAllLearningHistory()
}

// ---------------------------------------------------------------- Motivation (existing quote API) + Lofi

/**
 * Daily message: tries the quote API from Assessment 1 and falls back to a built-in supportive message.
 * The fallback is chosen by day of the year, so it is stable all day and needs no randomness.
 */
class MotivationRepositoryImpl(
    private val api: QuoteApi,
    private val clock: Clock
) : MotivationRepository {

    override suspend fun getDailyMessage(): MotivationMessage = try {
        val dto = api.getRandomQuote()
        val text = dto.quote?.takeIf { it.isNotBlank() }
        if (text != null) MotivationMessage(text, dto.author?.takeIf { it.isNotBlank() }, isOnline = true) else fallback()
    } catch (e: CancellationException) {
        throw e
    } catch (e: IOException) {
        fallback()
    } catch (e: RuntimeException) {
        fallback()
    }

    private fun fallback(): MotivationMessage {
        val index = LocalDate.now(clock).dayOfYear % SUPPORTIVE_MESSAGES.size
        return MotivationMessage(SUPPORTIVE_MESSAGES[index], author = null, isOnline = false)
    }

    companion object {
        /** Supportive, never punitive: no streak pressure and no guilt. */
        val SUPPORTIVE_MESSAGES = listOf(
            "Small, regular practice beats long, tiring sessions.",
            "Mistakes are useful - they show what to practise next.",
            "Short breaks help your memory. Rest is part of studying.",
            "Every question you try is progress, whatever the score.",
            "Revisit something you found hard. It gets easier each time.",
            "Study at your own pace. Consistency matters more than speed.",
            "Ask for help when you need it - that is a study skill too."
        )
    }
}

/**
 * Lofi study music from Jamendo's Creative Commons catalogue with built-in fallback tracks.
 * Streams existing, licensed tracks tagged "lofi". If no custom API key is supplied,
 * fallback Creative Commons tracks are loaded so music always works out-of-the-box.
 */
class LofiRepositoryImpl(
    private val api: JamendoApi,
    private val clientId: String = BuildConfig.JAMENDO_CLIENT_ID
) : LofiRepository {

    override suspend fun loadTracks(): LofiLoadResult {
        val key = clientId.ifBlank { DEFAULT_JAMENDO_CLIENT_ID }
        return try {
            val tracks = api.getTracks(clientId = key).results.orEmpty().mapNotNull { it.toDomain() }
            if (tracks.isNotEmpty()) {
                LofiLoadResult.Success(tracks)
            } else {
                LofiLoadResult.Success(FALLBACK_TRACKS)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            LofiLoadResult.Success(FALLBACK_TRACKS)
        }
    }

    companion object {
        private const val DEFAULT_JAMENDO_CLIENT_ID = "c44c5ebc"

        val FALLBACK_TRACKS = listOf(
            LofiTrack(
                id = "lofi_fallback_1",
                title = "Soft Rain & Lofi Beats",
                artist = "StudyFlow Beats",
                audioUrl = "https://cdn.pixabay.com/download/audio/2022/05/27/audio_1808fbf07a.mp3",
                durationSeconds = 180,
                licenseUrl = "https://pixabay.com/service/license-summary/",
                pageUrl = "https://pixabay.com/music/"
            ),
            LofiTrack(
                id = "lofi_fallback_2",
                title = "Chill Study Session",
                artist = "Lofi Lounge",
                audioUrl = "https://cdn.pixabay.com/download/audio/2022/01/18/audio_d0a13f69d2.mp3",
                durationSeconds = 210,
                licenseUrl = "https://pixabay.com/service/license-summary/",
                pageUrl = "https://pixabay.com/music/"
            ),
            LofiTrack(
                id = "lofi_fallback_3",
                title = "Coffee & Code",
                artist = "Midnight Focus",
                audioUrl = "https://cdn.pixabay.com/download/audio/2022/03/15/audio_c8c8a73467.mp3",
                durationSeconds = 200,
                licenseUrl = "https://pixabay.com/service/license-summary/",
                pageUrl = "https://pixabay.com/music/"
            )
        )
    }
}
