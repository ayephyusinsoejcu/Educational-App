package au.edu.jcu.assessment.studyflow.domain

import au.edu.jcu.assessment.studyflow.domain.logic.QuizScorer
import au.edu.jcu.assessment.studyflow.fakes.TestData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QuizScorerTest {

    @Test
    fun `score counts correct answers and percentage`() {
        val q = TestData.threeQuestions
        val answers = TestData.completedQuiz(listOf(q[0] to true, q[1] to true, q[2] to false)).answers
        val score = QuizScorer.score(answers)
        assertEquals(2, score.correct)
        assertEquals(3, score.total)
        assertEquals(1, score.incorrect)
        assertEquals(67, score.percent)
    }

    @Test
    fun `zero questions gives zero percent and does not divide by zero`() {
        val score = QuizScorer.score(emptyList())
        assertEquals(0, score.total)
        assertEquals(0, score.correct)
        assertEquals(0, score.percent)
        assertEquals(0, QuizScorer.percent(0, 0))
    }

    @Test
    fun `negative total is treated as no questions`() {
        assertEquals(0, QuizScorer.percent(3, -1))
    }

    @Test
    fun `percentage rounds to nearest whole number`() {
        assertEquals(33, QuizScorer.percent(1, 3))
        assertEquals(67, QuizScorer.percent(2, 3))
        assertEquals(100, QuizScorer.percent(10, 10))
        assertEquals(0, QuizScorer.percent(0, 10))
    }

    @Test
    fun `answer is correct only on exact match`() {
        val question = TestData.question("Capital of France?", correct = "Paris")
        assertTrue(QuizScorer.isCorrect(question, "Paris"))
        assertFalse(QuizScorer.isCorrect(question, "paris"))
        assertFalse(QuizScorer.isCorrect(question, "Lyon"))
        assertFalse(QuizScorer.isCorrect(question, ""))
    }
}
