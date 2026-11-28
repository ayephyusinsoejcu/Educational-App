package au.edu.jcu.assessment.studyflow.domain

import au.edu.jcu.assessment.studyflow.domain.logic.AnswerOutcome
import au.edu.jcu.assessment.studyflow.domain.logic.DifficultyRecommender
import au.edu.jcu.assessment.studyflow.domain.logic.RecommendationBasis
import au.edu.jcu.assessment.studyflow.domain.model.Difficulty
import au.edu.jcu.assessment.studyflow.domain.model.Subjects
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import kotlin.random.Random

class DifficultyRecommenderTest {

    private val recommender = DifficultyRecommender()
    private val subjects = Subjects.all
    private val cs = Subjects.InformationTechnology.id
    private val math = Subjects.Mathematics.id
    private var clockSeconds = 0L

    /** Builds [correct] right and [wrong] wrong answers for one subject, each a second newer than the last. */
    private fun outcomes(categoryId: Int, correct: Int, wrong: Int): List<AnswerOutcome> =
        List(correct) { true }.plus(List(wrong) { false }).map {
            AnswerOutcome(categoryId, it, Instant.ofEpochSecond(1_700_000_000 + clockSeconds++))
        }

    // ---------- threshold rules ----------

    @Test
    fun `difficultyFor follows the three rules at every boundary`() {
        assertEquals(Difficulty.EASY, DifficultyRecommender.difficultyFor(0))
        assertEquals(Difficulty.EASY, DifficultyRecommender.difficultyFor(49))
        assertEquals(Difficulty.MEDIUM, DifficultyRecommender.difficultyFor(50))
        assertEquals(Difficulty.MEDIUM, DifficultyRecommender.difficultyFor(79))
        assertEquals(Difficulty.HARD, DifficultyRecommender.difficultyFor(80))
        assertEquals(Difficulty.HARD, DifficultyRecommender.difficultyFor(100))
    }

    @Test
    fun `accuracy below 50 percent recommends Easy`() {
        val rec = recommender.recommend(outcomes(cs, 4, 6), subjects) // 40%
        assertEquals(Difficulty.EASY, rec.overall.difficulty)
        assertEquals(40, rec.overall.accuracyPercent)
        assertEquals(RecommendationBasis.OVERALL_HISTORY, rec.overall.basis)
    }

    @Test
    fun `exactly 50 percent recommends Medium`() {
        assertEquals(Difficulty.MEDIUM, recommender.recommend(outcomes(cs, 5, 5), subjects).overall.difficulty)
    }

    @Test
    fun `exactly 80 percent recommends Hard`() {
        assertEquals(Difficulty.HARD, recommender.recommend(outcomes(cs, 8, 2), subjects).overall.difficulty)
    }

    @Test
    fun `just under 80 percent over the full window is still Medium`() {
        // 39 of the most recent 50 = 78%
        assertEquals(Difficulty.MEDIUM, recommender.recommend(outcomes(cs, 39, 11), subjects).overall.difficulty)
        // 40 of 50 = 80%
        assertEquals(Difficulty.HARD, recommender.recommend(outcomes(cs, 40, 10), subjects).overall.difficulty)
    }

    @Test
    fun `accuracy is rounded down so 79 point 8 percent never counts as 80`() {
        val wide = DifficultyRecommender(recentWindow = 1_000)
        val rec = wide.recommend(outcomes(cs, 399, 101), subjects) // 79.8%
        assertEquals(79, rec.overall.accuracyPercent)
        assertEquals(Difficulty.MEDIUM, rec.overall.difficulty)
    }

    // ---------- insufficient history ----------

    @Test
    fun `no history gives a neutral introductory recommendation`() {
        val rec = recommender.recommend(emptyList(), subjects)
        assertEquals(RecommendationBasis.INTRODUCTORY, rec.overall.basis)
        assertEquals(Difficulty.MEDIUM, rec.overall.difficulty)
        assertNull(rec.overall.accuracyPercent)
        assertEquals(Subjects.InformationTechnology, rec.suggestedSubject)
        assertFalse(rec.needsExtraRevision)
        assertTrue(rec.overall.explanation.contains("10 more questions"))
    }

    @Test
    fun `nine answers is not enough and ten is enough`() {
        val nine = recommender.recommend(outcomes(cs, 9, 0), subjects)
        assertEquals(RecommendationBasis.INTRODUCTORY, nine.overall.basis)
        assertTrue(nine.overall.explanation.contains("1 more question"))

        val ten = recommender.recommend(outcomes(cs, 10, 0), subjects)
        assertEquals(RecommendationBasis.OVERALL_HISTORY, ten.overall.basis)
        assertEquals(Difficulty.HARD, ten.overall.difficulty)
    }

    // ---------- per-subject advice and weakest subject ----------

    @Test
    fun `each subject gets its own level and the weakest subject is flagged for revision`() {
        val history = outcomes(cs, 5, 0) + outcomes(math, 1, 4) // CS 100%, Math 20%
        val rec = recommender.recommend(history, subjects)

        assertEquals(Difficulty.HARD, rec.adviceFor(Subjects.InformationTechnology).difficulty)
        assertEquals(RecommendationBasis.SUBJECT_HISTORY, rec.adviceFor(Subjects.InformationTechnology).basis)
        assertEquals(Difficulty.EASY, rec.adviceFor(Subjects.Mathematics).difficulty)

        assertEquals(Subjects.Mathematics, rec.suggestedSubject)
        assertTrue(rec.needsExtraRevision)
        assertTrue(rec.subjectExplanation.contains("Mathematics"))
        assertTrue(rec.subjectExplanation.contains("20%"))
    }

    @Test
    fun `a subject with too few answers falls back to the overall advice and says so`() {
        val history = outcomes(cs, 10, 0) + outcomes(Subjects.Business.id, 1, 1) // Business has only 2
        val rec = recommender.recommend(history, subjects)
        val advice = rec.adviceFor(Subjects.Business)
        assertEquals(rec.overall.difficulty, advice.difficulty)
        assertTrue(advice.explanation.contains("only 2 recent answers"))
    }

    @Test
    fun `weakest subject ties are broken deterministically by lowest id`() {
        val history = outcomes(Subjects.Mathematics.id, 3, 2) + outcomes(Subjects.Science.id, 3, 2) // both 60%
        val rec = recommender.recommend(history, subjects)
        assertEquals(Subjects.Science, rec.suggestedSubject) // id 17 < 19
        assertTrue(rec.needsExtraRevision)
    }

    @Test
    fun `when every subject is strong the least practised subject is suggested without extra revision`() {
        val history = outcomes(cs, 6, 0) + outcomes(math, 5, 0)
        val rec = recommender.recommend(history, subjects)
        assertFalse(rec.needsExtraRevision)
        assertEquals(Subjects.Science, rec.suggestedSubject) // first subject with zero answers
    }

    // ---------- recent window, determinism, validation ----------

    @Test
    fun `only the most recent window of answers counts`() {
        val old = outcomes(cs, 0, 10)   // 10 old wrong answers
        val recent = outcomes(cs, 50, 0) // 50 newer correct answers
        val rec = recommender.recommend(old + recent, subjects)
        assertEquals(100, rec.overall.accuracyPercent)
        assertEquals(50, rec.overall.answeredCount)
        assertEquals(Difficulty.HARD, rec.overall.difficulty)
    }

    @Test
    fun `result does not depend on the order the history is supplied in`() {
        val history = outcomes(cs, 7, 3) + outcomes(math, 2, 4) + outcomes(Subjects.Science.id, 4, 1)
        assertEquals(
            recommender.recommend(history, subjects),
            recommender.recommend(history.shuffled(Random(7)), subjects)
        )
    }

    @Test
    fun `recommending is repeatable`() {
        val history = outcomes(cs, 6, 4)
        assertEquals(recommender.recommend(history, subjects), recommender.recommend(history, subjects))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `an empty subject list is rejected`() {
        recommender.recommend(emptyList(), emptyList())
    }

    @Test
    fun `explanations describe suggestions and never judge ability`() {
        val text = recommender.recommend(outcomes(cs, 2, 8), subjects).overall.explanation.lowercase()
        assertTrue(text.contains("suggest"))
        assertTrue(text.contains("you can choose any level"))
        assertFalse(text.contains("smart"))
        assertFalse(text.contains("intelligen"))
        assertFalse(text.contains("weak student"))
    }
}
