package au.edu.jcu.assessment.studyflow.domain.logic

import au.edu.jcu.assessment.studyflow.domain.model.DailyActivity
import au.edu.jcu.assessment.studyflow.domain.model.LearningStatistics
import au.edu.jcu.assessment.studyflow.domain.model.QuizSessionSummary
import au.edu.jcu.assessment.studyflow.domain.model.StatsPeriod
import au.edu.jcu.assessment.studyflow.domain.model.SubjectAccuracy
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt

/** Raw numbers read from Room (already filtered to the selected period). */
data class RawStatistics(
    val totalAnswered: Int,
    val correctAnswers: Int,
    val sessions: List<QuizSessionSummary>,
    val subjectTotals: List<SubjectAccuracy>,
    val studySeconds: Long,
    val flashcardsReviewed: Int,
    val flashcardsMastered: Int
)

/**
 * Turns raw database numbers into the figures shown on the Progress screen.
 * Pure Kotlin: no database or Android classes, so every formula is unit-tested.
 */
object StatisticsCalculator {

    fun build(raw: RawStatistics, period: StatsPeriod, today: LocalDate, zone: ZoneId): LearningStatistics {
        val answered = raw.totalAnswered
        val correct = raw.correctAnswers.coerceIn(0, answered)

        // Overall accuracy = total correct / total answered (null instead of dividing by zero).
        val accuracy = if (answered == 0) null else QuizScorer.percent(correct, answered)

        // Average quiz score = mean of each quiz's own percentage.
        val scored = raw.sessions.filter { it.totalQuestions > 0 }
        val average = if (scored.isEmpty()) null
        else scored.map { it.correctAnswers * 100.0 / it.totalQuestions }.average().roundToInt()

        val (strongest, weakest) = strongestAndWeakest(raw.subjectTotals)

        return LearningStatistics(
            period = period,
            completedQuizzes = raw.sessions.size,
            totalAnswered = answered,
            correctAnswers = correct,
            incorrectAnswers = answered - correct,
            accuracyPercent = accuracy,
            averageScorePercent = average,
            studySeconds = raw.studySeconds,
            weeklyActivity = lastSevenDays(raw.sessions, today, zone),
            subjects = raw.subjectTotals.filter { it.answered > 0 }.sortedBy { it.categoryName },
            strongestSubject = strongest,
            weakestSubject = weakest,
            recentQuizzes = raw.sessions.sortedByDescending { it.completedAt }.take(RECENT_QUIZ_COUNT),
            flashcardsReviewed = raw.flashcardsReviewed,
            flashcardsMastered = raw.flashcardsMastered
        )
    }

    /**
     * Strongest = highest accuracy, weakest = lowest accuracy (ties: more answers wins, then name).
     * With fewer than two subjects, or when all subjects are equal, there is no meaningful comparison,
     * so both are null rather than calling the same subject "strongest" and "weakest".
     */
    fun strongestAndWeakest(subjects: List<SubjectAccuracy>): Pair<SubjectAccuracy?, SubjectAccuracy?> {
        val withData = subjects.filter { it.answered > 0 }
        if (withData.size < 2) return null to null
        val sorted = withData.sortedWith(
            compareByDescending<SubjectAccuracy> { it.correct * 1.0 / it.answered }
                .thenByDescending { it.answered }
                .thenBy { it.categoryName }
        )
        val best = sorted.first()
        val worst = sorted.last()
        val equal = best.correct.toLong() * worst.answered == worst.correct.toLong() * best.answered
        return if (equal) null to null else best to worst
    }

    /** Questions answered per day for the 7 days ending today (oldest first), including days with 0. */
    fun lastSevenDays(sessions: List<QuizSessionSummary>, today: LocalDate, zone: ZoneId): List<DailyActivity> {
        val perDay = sessions
            .groupBy { it.completedAt.atZone(zone).toLocalDate() }
            .mapValues { (_, list) -> list.sumOf { it.totalQuestions } }
        return (6 downTo 0).map { offset ->
            val date = today.minusDays(offset.toLong())
            DailyActivity(date, perDay[date] ?: 0)
        }
    }

    const val RECENT_QUIZ_COUNT = 5
}
