package au.edu.jcu.assessment.studyflow.data

import au.edu.jcu.assessment.studyflow.data.remote.dto.TriviaQuestionDto
import au.edu.jcu.assessment.studyflow.data.remote.toDomain
import au.edu.jcu.assessment.studyflow.domain.model.Difficulty
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class RemoteMappersTest {

    private fun dto(
        question: String? = "What is 2 &gt; 1?",
        correct: String? = "True &amp; obvious",
        wrong: List<String>? = listOf("False", "&quot;Maybe&quot;"),
        difficulty: String? = "easy"
    ) = TriviaQuestionDto("multiple", difficulty, "Science: Computers", question, correct, wrong)

    @Test fun `maps and decodes a valid question`() {
        val q = dto().toDomain(requestedCategoryId = 18)!!
        assertEquals("What is 2 > 1?", q.text)
        assertEquals("True & obvious", q.correctAnswer)
        assertEquals(listOf("False", "\"Maybe\""), q.incorrectAnswers)
        assertEquals(18, q.categoryId)
        assertEquals(Difficulty.EASY, q.difficulty)
    }

    @Test fun `the same question always gets the same id`() {
        assertEquals(dto().toDomain(18)!!.id, dto().toDomain(18)!!.id)
    }

    @Test fun `different category or difficulty gives a different id`() {
        assertNotNull(dto().toDomain(18))
        assertNotEquals(dto().toDomain(18)!!.id, dto().toDomain(19)!!.id)
        assertNotEquals(dto().toDomain(18)!!.id, dto(difficulty = "hard").toDomain(18)!!.id)
    }

    @Test fun `malformed questions are dropped instead of crashing`() {
        assertNull(dto(question = null).toDomain(18))
        assertNull(dto(question = "   ").toDomain(18))
        assertNull(dto(correct = null).toDomain(18))
        assertNull(dto(wrong = null).toDomain(18))
        assertNull(dto(wrong = emptyList()).toDomain(18))
        assertNull(dto(difficulty = "impossible").toDomain(18))
        assertNull(dto(difficulty = null).toDomain(18))
    }

    @Test fun `wrong answers equal to the correct answer or duplicated are removed`() {
        val q = dto(correct = "Yes", wrong = listOf("Yes", "No", "No", "Maybe")).toDomain(18)!!
        assertEquals(listOf("No", "Maybe"), q.incorrectAnswers)
    }

    @Test fun `a question with no usable wrong answers is dropped`() {
        assertNull(dto(correct = "Yes", wrong = listOf("Yes")).toDomain(18))
    }
}
