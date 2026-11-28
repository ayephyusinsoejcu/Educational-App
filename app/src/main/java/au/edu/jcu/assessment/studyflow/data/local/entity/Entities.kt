package au.edu.jcu.assessment.studyflow.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import au.edu.jcu.assessment.studyflow.domain.model.CalendarEventType
import au.edu.jcu.assessment.studyflow.domain.model.Difficulty
import au.edu.jcu.assessment.studyflow.domain.model.RevisionStatus
import java.time.Instant
import java.time.LocalDate

/**
 * Relationships (ER summary):
 *
 *   QuestionEntity 1 ─── * AnswerRecordEntity * ─── 1 QuizSessionEntity
 *   QuestionEntity 1 ─── 0..1 RevisionCardEntity        (one card per question = no duplicates)
 *   StudySessionEntity and CalendarEventEntity stand alone.
 *
 * Deleting a quiz session cascades to its answer records. A question cannot be deleted while
 * answers refer to it (RESTRICT), so history can never lose the question it was about.
 */

/** A question cached on the device. [id] is a content hash (see QuestionIds) so duplicates collapse into one row. */
@Entity(
    tableName = "questions",
    indices = [Index(value = ["categoryId", "difficulty"])]
)
data class QuestionEntity(
    @PrimaryKey val id: String,
    val text: String,
    val categoryId: Int,
    val difficulty: Difficulty,
    val correctAnswer: String,
    val incorrectAnswers: List<String>,
    val cachedAt: Instant
)

/** One completed quiz. Score and totals are NOT stored here; they are derived from the answer records. */
@Entity(
    tableName = "quiz_sessions",
    indices = [Index(value = ["completedAt"])]
)
data class QuizSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val categoryId: Int,
    val categoryName: String,
    val difficulty: Difficulty,
    val completedAt: Instant,
    val durationSeconds: Long
)

@Entity(
    tableName = "answer_records",
    foreignKeys = [
        ForeignKey(
            entity = QuizSessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["quizSessionId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = QuestionEntity::class,
            parentColumns = ["id"],
            childColumns = ["questionId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["quizSessionId"]),
        Index(value = ["questionId"]),
        // A question can only be answered once per quiz.
        Index(value = ["quizSessionId", "questionId"], unique = true)
    ]
)
data class AnswerRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val quizSessionId: Long,
    val questionId: String,
    val selectedAnswer: String,
    val isCorrect: Boolean
)

/** Flashcard for a missed question. The unique index on [questionId] prevents duplicate cards. */
@Entity(
    tableName = "revision_cards",
    foreignKeys = [
        ForeignKey(
            entity = QuestionEntity::class,
            parentColumns = ["id"],
            childColumns = ["questionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["questionId"], unique = true),
        Index(value = ["status", "nextReviewDate"])
    ]
)
data class RevisionCardEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val questionId: String,
    val intervalDays: Int,
    val nextReviewDate: LocalDate,
    val status: RevisionStatus,
    val timesReviewed: Int = 0,
    val lastReviewedOn: LocalDate? = null
)

/** A completed focus-timer session. */
@Entity(
    tableName = "study_sessions",
    indices = [Index(value = ["completedAt"])]
)
data class StudySessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val durationSeconds: Long,
    val completedAt: Instant
)

/** Academic calendar entry (seeded from the JCU calendar; the app can also add its own). */
@Entity(
    tableName = "calendar_events",
    indices = [Index(value = ["startDate"]), Index(value = ["type", "endDate"])]
)
data class CalendarEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val startDate: LocalDate,
    val endDate: LocalDate,
    val type: CalendarEventType,
    val trimesterCode: String
)
