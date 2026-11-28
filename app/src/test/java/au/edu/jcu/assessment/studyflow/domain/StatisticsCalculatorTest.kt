package au.edu.jcu.assessment.studyflow.domain

import au.edu.jcu.assessment.studyflow.domain.logic.RawStatistics
import au.edu.jcu.assessment.studyflow.domain.logic.StatisticsCalculator
import au.edu.jcu.assessment.studyflow.domain.model.Difficulty
import au.edu.jcu.assessment.studyflow.domain.model.QuizSessionSummary
import au.edu.jcu.assessment.studyflow.domain.model.StatsPeriod
import au.edu.jcu.assessment.studyflow.domain.model.SubjectAccuracy
import au.edu.jcu.assessment.studyflow.ui.progress.weeklySummaryText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class StatisticsCalculatorTest {

    private val zone = ZoneId.of("Asia/Singapore")
    private val today = LocalDate.of(2026, 11, 27)

    private fun session(id: Long, correct: Int, total: Int, at: String = "2026-11-27T02:00:00Z") = QuizSessionSummary(
        id = id, categoryId = 18, categoryName = "Information Technology", difficulty = Difficulty.EASY,
        completedAt = Instant.parse(at), durationSeconds = 60, totalQuestions = total, correctAnswers = correct
    )

    private fun raw(
        answered: Int = 0, correct: Int = 0,
        sessions: List<QuizSessionSummary> = emptyList(),
        subjects: List<SubjectAccuracy> = emptyList(),
        study: Long = 0, reviewed: Int = 0, mastered: Int = 0
    ) = RawStatistics(answered, correct, sessions, subjects, study, reviewed, mastered)

    private fun build(r: RawStatistics) = StatisticsCalculator.build(r, StatsPeriod.ALL, today, zone)

    // ---------- empty / zero ----------

    @Test
    fun `no history gives null percentages instead of dividing by zero`() {
        val stats = build(raw())
        assertEquals(0, stats.completedQuizzes)
        assertEquals(0, stats.totalAnswered)
        assertNull(stats.accuracyPercent)
        assertNull(stats.averageScorePercent)
        assertFalse(stats.hasData)
        assertNull(stats.strongestSubject)
        assertNull(stats.weakestSubject)
        assertEquals(7, stats.weeklyActivity.size)
        assertTrue(stats.weeklyActivity.all { it.questionsAnswered == 0 })
    }

    // ---------- totals and accuracy ----------

    @Test
    fun `overall accuracy is total correct divided by total answered`() {
        val stats = build(raw(answered = 20, correct = 17, sessions = listOf(session(1, 17, 20))))
        assertEquals(85, stats.accuracyPercent)
        assertEquals(17, stats.correctAnswers)
        assertEquals(3, stats.incorrectAnswers)
        assertEquals(20, stats.totalAnswered)
        assertTrue(stats.hasData)
    }

    @Test
    fun `accuracy is pooled across quizzes not averaged`() {
        // 9/10 and 1/30 -> pooled 10/40 = 25%, whereas the mean of the two scores would be 47%
        val stats = build(raw(answered = 40, correct = 10, sessions = listOf(session(1, 9, 10), session(2, 1, 30))))
        assertEquals(25, stats.accuracyPercent)
    }

    @Test
    fun `average quiz score is the mean of each quiz score`() {
        val stats = build(raw(answered = 20, correct = 15, sessions = listOf(session(1, 10, 10), session(2, 5, 10))))
        assertEquals(75, stats.averageScorePercent)
    }

    @Test
    fun `quizzes with zero questions are ignored in the average`() {
        val stats = build(raw(answered = 10, correct = 10, sessions = listOf(session(1, 10, 10), session(2, 0, 0))))
        assertEquals(100, stats.averageScorePercent)
        assertEquals(2, stats.completedQuizzes)
    }

    @Test
    fun `study time and flashcard counts are passed through`() {
        val stats = build(raw(study = 3_600, reviewed = 12, mastered = 4))
        assertEquals(3_600, stats.studySeconds)
        assertEquals(12, stats.flashcardsReviewed)
        assertEquals(4, stats.flashcardsMastered)
        assertTrue(stats.hasData) // study time alone counts as activity
    }

    @Test
    fun `correct answers can never exceed answered`() {
        assertEquals(5, build(raw(answered = 5, correct = 9)).correctAnswers)
    }

    // ---------- subjects ----------

    @Test
    fun `strongest and weakest subjects are identified`() {
        val subjects = listOf(
            SubjectAccuracy(18, "Information Technology", 10, 9),
            SubjectAccuracy(19, "Mathematics", 10, 5),
            SubjectAccuracy(25, "Business", 10, 7)
        )
        val stats = build(raw(answered = 30, correct = 21, subjects = subjects))
        assertEquals("Information Technology", stats.strongestSubject?.categoryName)
        assertEquals("Mathematics", stats.weakestSubject?.categoryName)
    }

    @Test
    fun `strongest and weakest are null for one subject or equal results`() {
        assertEquals(null to null, StatisticsCalculator.strongestAndWeakest(listOf(SubjectAccuracy(18, "CS", 10, 5))))
        val equal = listOf(SubjectAccuracy(18, "CS", 10, 5), SubjectAccuracy(19, "Maths", 20, 10))
        assertEquals(null to null, StatisticsCalculator.strongestAndWeakest(equal))
    }

    @Test
    fun `subjects with no answers are excluded`() {
        val stats = build(raw(subjects = listOf(SubjectAccuracy(18, "CS", 0, 0), SubjectAccuracy(19, "Maths", 4, 2))))
        assertEquals(listOf("Maths"), stats.subjects.map { it.categoryName })
    }

    // ---------- weekly activity ----------

    @Test
    fun `weekly activity covers 7 days and groups by local date`() {
        val sessions = listOf(
            session(1, 5, 10, "2026-11-27T02:00:00Z"),  // today 10:00 Singapore
            session(2, 3, 5, "2026-11-21T02:00:00Z"),   // 6 days ago: the oldest day shown
            session(3, 9, 9, "2026-11-20T02:00:00Z")    // 7 days ago: outside the window
        )
        val week = StatisticsCalculator.lastSevenDays(sessions, today, zone)
        assertEquals(7, week.size)
        assertEquals(LocalDate.of(2026, 11, 21), week.first().date)
        assertEquals(5, week.first().questionsAnswered)
        assertEquals(today, week.last().date)
        assertEquals(10, week.last().questionsAnswered)
        assertEquals(15, week.sumOf { it.questionsAnswered })
    }

    @Test
    fun `a late night UTC session belongs to the next local day`() {
        // 17:00 UTC on the 26th is 01:00 on the 27th in Singapore
        val week = StatisticsCalculator.lastSevenDays(listOf(session(1, 1, 4, "2026-11-26T17:00:00Z")), today, zone)
        assertEquals(4, week.last().questionsAnswered)
        assertEquals(0, week[5].questionsAnswered)
    }

    @Test
    fun `several quizzes on one day are added together`() {
        val week = StatisticsCalculator.lastSevenDays(
            listOf(session(1, 1, 4), session(2, 2, 6)), today, zone
        )
        assertEquals(10, week.last().questionsAnswered)
    }

    @Test
    fun `recent quizzes are the five newest first`() {
        val sessions = (1..7).map { session(it.toLong(), 1, 2, "2026-11-2${it}T02:00:00Z") }
        val recent = build(raw(sessions = sessions)).recentQuizzes
        assertEquals(5, recent.size)
        assertEquals(7L, recent.first().id)
        assertEquals(3L, recent.last().id)
    }

    // ---------- accessible chart summary ----------

    @Test
    fun `chart summary describes empty and busy weeks in words`() {
        val empty = StatisticsCalculator.lastSevenDays(emptyList(), today, zone)
        assertEquals("No questions answered in the last 7 days.", weeklySummaryText(empty))

        val busy = StatisticsCalculator.lastSevenDays(listOf(session(1, 5, 10)), today, zone)
        val text = weeklySummaryText(busy)
        assertTrue(text.contains("10 questions"))
        assertTrue(text.contains("Friday")) // 27 Nov 2026 is a Friday
        assertTrue(text.contains("1 active day"))
    }
}
