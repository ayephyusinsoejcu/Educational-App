package au.edu.jcu.assessment.studyflow.domain.logic

import au.edu.jcu.assessment.studyflow.domain.model.Difficulty
import java.util.UUID

/**
 * Open Trivia DB questions have no id, so we create a stable one from their content.
 * The same question downloaded twice gets the same id, which is how the cache and the
 * revision cards avoid duplicates.
 */
object QuestionIds {
    fun of(categoryId: Int, difficulty: Difficulty, questionText: String): String =
        UUID.nameUUIDFromBytes("$categoryId|${difficulty.apiValue}|${questionText.trim()}".toByteArray()).toString()
}
