package au.edu.jcu.assessment.studyflow.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import au.edu.jcu.assessment.studyflow.data.local.entity.AnswerRecordEntity
import au.edu.jcu.assessment.studyflow.data.local.entity.CalendarEventEntity
import au.edu.jcu.assessment.studyflow.data.local.entity.QuestionEntity
import au.edu.jcu.assessment.studyflow.data.local.entity.QuizSessionEntity
import au.edu.jcu.assessment.studyflow.data.local.entity.RevisionCardEntity
import au.edu.jcu.assessment.studyflow.data.local.entity.StudySessionEntity
import au.edu.jcu.assessment.studyflow.data.local.model.AnswerOutcomeRow
import au.edu.jcu.assessment.studyflow.data.local.model.QuizSessionRow
import au.edu.jcu.assessment.studyflow.data.local.model.RevisionCardWithQuestionRow
import au.edu.jcu.assessment.studyflow.data.local.model.SubjectTotalsRow
import au.edu.jcu.assessment.studyflow.data.local.model.TotalsRow
import au.edu.jcu.assessment.studyflow.domain.model.CalendarEventType
import au.edu.jcu.assessment.studyflow.domain.model.Difficulty
import au.edu.jcu.assessment.studyflow.domain.model.RevisionStatus
import kotlinx.coroutines.flow.Flow
import java.time.Instant
import java.time.LocalDate

/** Shared SQL: one row per quiz with its score derived from the answer records (single source of truth). */
internal const val SESSION_SUMMARY_SELECT =
    "SELECT s.id AS sessionId, s.categoryId AS categoryId, s.categoryName AS categoryName, " +
        "s.difficulty AS difficulty, s.completedAt AS completedAt, s.durationSeconds AS durationSeconds, " +
        "COUNT(a.id) AS totalQuestions, COALESCE(SUM(a.isCorrect), 0) AS correctAnswers " +
        "FROM quiz_sessions s LEFT JOIN answer_records a ON a.quizSessionId = s.id "

@Dao
interface QuizDao {
    // ----- question cache -----
    /** IGNORE = a question that is already cached is not inserted twice. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertQuestions(questions: List<QuestionEntity>)

    @Query("SELECT COUNT(*) FROM questions WHERE categoryId = :categoryId AND difficulty = :difficulty")
    suspend fun countCached(categoryId: Int, difficulty: Difficulty): Int

    @Query("SELECT COUNT(*) FROM questions WHERE categoryId = :categoryId AND difficulty = :difficulty")
    fun observeCachedCount(categoryId: Int, difficulty: Difficulty): Flow<Int>

    @Query("SELECT * FROM questions WHERE categoryId = :categoryId AND difficulty = :difficulty ORDER BY RANDOM() LIMIT :limit")
    suspend fun randomCached(categoryId: Int, difficulty: Difficulty, limit: Int): List<QuestionEntity>

    /** Removes old cached questions, but never ones that history or flashcards still need. */
    @Query(
        "DELETE FROM questions WHERE cachedAt < :before " +
            "AND id NOT IN (SELECT questionId FROM answer_records) " +
            "AND id NOT IN (SELECT questionId FROM revision_cards)"
    )
    suspend fun trimCache(before: Instant)

    // ----- sessions and answers -----
    @Insert
    suspend fun insertSession(session: QuizSessionEntity): Long

    @Insert
    suspend fun insertAnswers(answers: List<AnswerRecordEntity>)

    @Query(SESSION_SUMMARY_SELECT + "WHERE s.id = :sessionId GROUP BY s.id")
    suspend fun getSessionSummary(sessionId: Long): QuizSessionRow?

    @Query("SELECT * FROM answer_records WHERE quizSessionId = :sessionId ORDER BY id")
    suspend fun getAnswers(sessionId: Long): List<AnswerRecordEntity>

    @Query("SELECT * FROM questions WHERE id IN (:ids)")
    suspend fun getQuestionsByIds(ids: List<String>): List<QuestionEntity>

    @Query(SESSION_SUMMARY_SELECT + "GROUP BY s.id ORDER BY s.completedAt DESC, s.id DESC")
    fun observeHistory(): Flow<List<QuizSessionRow>>

    /** Newest answers first, used by the DifficultyRecommender. */
    @Query(
        "SELECT s.categoryId AS categoryId, a.isCorrect AS isCorrect, s.completedAt AS answeredAt " +
            "FROM answer_records a JOIN quiz_sessions s ON a.quizSessionId = s.id " +
            "ORDER BY s.completedAt DESC, a.id DESC LIMIT :limit"
    )
    fun observeRecentOutcomes(limit: Int): Flow<List<AnswerOutcomeRow>>
}

@Dao
interface StatisticsDao {
    @Query(
        "SELECT COUNT(a.id) AS answered, COALESCE(SUM(a.isCorrect), 0) AS correct " +
            "FROM answer_records a JOIN quiz_sessions s ON a.quizSessionId = s.id WHERE s.completedAt >= :since"
    )
    fun observeTotals(since: Instant): Flow<TotalsRow>

    @Query(
        "SELECT s.categoryId AS categoryId, s.categoryName AS categoryName, COUNT(a.id) AS answered, " +
            "COALESCE(SUM(a.isCorrect), 0) AS correct " +
            "FROM quiz_sessions s JOIN answer_records a ON a.quizSessionId = s.id " +
            "WHERE s.completedAt >= :since GROUP BY s.categoryId, s.categoryName"
    )
    fun observeSubjectTotals(since: Instant): Flow<List<SubjectTotalsRow>>

    @Query(SESSION_SUMMARY_SELECT + "WHERE s.completedAt >= :since GROUP BY s.id ORDER BY s.completedAt DESC, s.id DESC")
    fun observeSessionsSince(since: Instant): Flow<List<QuizSessionRow>>

    @Query(
        "SELECT COUNT(a.id) FROM answer_records a JOIN quiz_sessions s ON a.quizSessionId = s.id " +
            "WHERE s.completedAt >= :from AND s.completedAt < :to"
    )
    fun observeAnsweredBetween(from: Instant, to: Instant): Flow<Int>
}

@Dao
interface RevisionDao {
    @Query("SELECT * FROM revision_cards WHERE questionId IN (:questionIds)")
    suspend fun getByQuestionIds(questionIds: List<String>): List<RevisionCardEntity>

    @Query("SELECT * FROM revision_cards WHERE id = :id")
    suspend fun getById(id: Long): RevisionCardEntity?

    /** REPLACE + the unique index on questionId means "create or update", never a duplicate. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(cards: List<RevisionCardEntity>)

    @Update
    suspend fun update(card: RevisionCardEntity)

    @Transaction
    @Query(
        "SELECT * FROM revision_cards WHERE status = :status AND nextReviewDate <= :today " +
            "ORDER BY nextReviewDate, id"
    )
    fun observeDue(today: LocalDate, status: RevisionStatus): Flow<List<RevisionCardWithQuestionRow>>

    @Query("SELECT COUNT(*) FROM revision_cards WHERE status = :status AND nextReviewDate <= :today")
    fun observeDueCount(today: LocalDate, status: RevisionStatus): Flow<Int>

    @Query("SELECT COUNT(*) FROM revision_cards")
    fun observeTotalCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM revision_cards WHERE status = :status")
    fun observeStatusCount(status: RevisionStatus): Flow<Int>

    @Query("SELECT COUNT(*) FROM revision_cards WHERE lastReviewedOn = :day")
    fun observeReviewedOn(day: LocalDate): Flow<Int>

    @Query("SELECT COUNT(*) FROM revision_cards WHERE lastReviewedOn >= :since")
    fun observeReviewedSince(since: LocalDate): Flow<Int>
}

@Dao
interface StudySessionDao {
    @Insert
    suspend fun insert(session: StudySessionEntity): Long

    @Query("SELECT COALESCE(SUM(durationSeconds), 0) FROM study_sessions WHERE completedAt >= :since")
    fun observeTotalSeconds(since: Instant): Flow<Long>
}

@Dao
interface CalendarDao {
    @Query("SELECT COUNT(*) FROM calendar_events")
    suspend fun count(): Int

    @Insert
    suspend fun insertAll(events: List<CalendarEventEntity>)

    @Query("SELECT * FROM calendar_events ORDER BY startDate, id")
    fun observeAll(): Flow<List<CalendarEventEntity>>

    /** The next exam period that has not finished yet (so an exam in progress still counts). */
    @Query("SELECT * FROM calendar_events WHERE type = :type AND endDate >= :today ORDER BY startDate LIMIT 1")
    fun observeNext(today: LocalDate, type: CalendarEventType): Flow<CalendarEventEntity?>
}

/**
 * Deleting learning history. An abstract class (not an interface) so it can contain a
 * @Transaction method: either everything is deleted, or nothing is.
 */
@Dao
abstract class LearningHistoryDao {
    @Query("DELETE FROM revision_cards") abstract suspend fun deleteRevisionCards()
    @Query("DELETE FROM answer_records") abstract suspend fun deleteAnswerRecords()
    @Query("DELETE FROM quiz_sessions") abstract suspend fun deleteQuizSessions()
    @Query("DELETE FROM study_sessions") abstract suspend fun deleteStudySessions()

    @Transaction
    open suspend fun deleteAllLearningHistory() {
        deleteRevisionCards()
        deleteAnswerRecords()   // before sessions, although CASCADE would also handle it
        deleteQuizSessions()
        deleteStudySessions()
    }
}
