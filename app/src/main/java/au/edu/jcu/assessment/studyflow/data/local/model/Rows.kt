package au.edu.jcu.assessment.studyflow.data.local.model

import androidx.room.Embedded
import androidx.room.Relation
import au.edu.jcu.assessment.studyflow.data.local.entity.QuestionEntity
import au.edu.jcu.assessment.studyflow.data.local.entity.RevisionCardEntity
import au.edu.jcu.assessment.studyflow.domain.model.Difficulty
import java.time.Instant

/** Query result shapes. Column aliases in the SQL must match these property names. */

data class QuizSessionRow(
    val sessionId: Long,
    val categoryId: Int,
    val categoryName: String,
    val difficulty: Difficulty,
    val completedAt: Instant,
    val durationSeconds: Long,
    val totalQuestions: Int,
    val correctAnswers: Int
)

data class TotalsRow(val answered: Int, val correct: Int)

data class SubjectTotalsRow(
    val categoryId: Int,
    val categoryName: String,
    val answered: Int,
    val correct: Int
)

data class AnswerOutcomeRow(val categoryId: Int, val isCorrect: Boolean, val answeredAt: Instant)

data class RevisionCardWithQuestionRow(
    @Embedded val card: RevisionCardEntity,
    @Relation(parentColumn = "questionId", entityColumn = "id")
    val question: QuestionEntity
)
