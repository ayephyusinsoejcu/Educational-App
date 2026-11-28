package au.edu.jcu.assessment.studyflow.domain.logic

import au.edu.jcu.assessment.studyflow.domain.model.AnsweredQuestion
import au.edu.jcu.assessment.studyflow.domain.model.Question
import kotlin.math.roundToInt

data class QuizScore(val correct: Int, val total: Int) {
    val incorrect: Int get() = total - correct
    val percent: Int get() = QuizScorerPercent.of(correct, total)
}

/** Small helper so [QuizScore] and [QuizScorer] share the same safe percentage rule. */
internal object QuizScorerPercent {
    /** Percentage rounded to a whole number; 0 when there are no questions (no division by zero). */
    fun of(correct: Int, total: Int): Int =
        if (total <= 0) 0 else (correct * 100.0 / total).roundToInt()
}

object QuizScorer {
    /** A selected answer is correct only if it equals the stored correct answer exactly. */
    fun isCorrect(question: Question, selectedAnswer: String): Boolean =
        question.correctAnswer == selectedAnswer

    fun score(answers: List<AnsweredQuestion>): QuizScore =
        QuizScore(correct = answers.count { it.isCorrect }, total = answers.size)

    fun percent(correct: Int, total: Int): Int = QuizScorerPercent.of(correct, total)
}
