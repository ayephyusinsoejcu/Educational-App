package au.edu.jcu.assessment.studyflow.data.repository

import au.edu.jcu.assessment.studyflow.data.local.entity.CalendarEventEntity
import au.edu.jcu.assessment.studyflow.data.local.entity.QuestionEntity
import au.edu.jcu.assessment.studyflow.data.local.entity.RevisionCardEntity
import au.edu.jcu.assessment.studyflow.data.local.model.QuizSessionRow
import au.edu.jcu.assessment.studyflow.data.local.model.RevisionCardWithQuestionRow
import au.edu.jcu.assessment.studyflow.domain.model.CalendarEvent
import au.edu.jcu.assessment.studyflow.domain.model.Question
import au.edu.jcu.assessment.studyflow.domain.model.QuizSessionSummary
import au.edu.jcu.assessment.studyflow.domain.model.RevisionCard
import au.edu.jcu.assessment.studyflow.domain.model.RevisionCardWithQuestion
import java.time.Instant

/** Conversions between database entities (data layer) and domain models (what the rest of the app sees). */

internal fun QuestionEntity.toDomain() = Question(
    id = id, text = text, categoryId = categoryId, difficulty = difficulty,
    correctAnswer = correctAnswer, incorrectAnswers = incorrectAnswers
)

internal fun Question.toEntity(cachedAt: Instant) = QuestionEntity(
    id = id, text = text, categoryId = categoryId, difficulty = difficulty,
    correctAnswer = correctAnswer, incorrectAnswers = incorrectAnswers, cachedAt = cachedAt
)

internal fun QuizSessionRow.toDomain() = QuizSessionSummary(
    id = sessionId, categoryId = categoryId, categoryName = categoryName, difficulty = difficulty,
    completedAt = completedAt, durationSeconds = durationSeconds,
    totalQuestions = totalQuestions, correctAnswers = correctAnswers
)

internal fun RevisionCardEntity.toDomain() = RevisionCard(
    id = id, questionId = questionId, intervalDays = intervalDays, nextReviewDate = nextReviewDate,
    status = status, timesReviewed = timesReviewed, lastReviewedOn = lastReviewedOn
)

internal fun RevisionCard.toEntity() = RevisionCardEntity(
    id = id, questionId = questionId, intervalDays = intervalDays, nextReviewDate = nextReviewDate,
    status = status, timesReviewed = timesReviewed, lastReviewedOn = lastReviewedOn
)

internal fun RevisionCardWithQuestionRow.toDomain() =
    RevisionCardWithQuestion(card = card.toDomain(), question = question.toDomain())

internal fun CalendarEventEntity.toDomain() = CalendarEvent(
    id = id, title = title, startDate = startDate, endDate = endDate, type = type, trimesterCode = trimesterCode
)
