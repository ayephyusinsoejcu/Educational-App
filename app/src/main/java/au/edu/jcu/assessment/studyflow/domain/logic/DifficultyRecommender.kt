package au.edu.jcu.assessment.studyflow.domain.logic

import au.edu.jcu.assessment.studyflow.domain.model.Difficulty
import au.edu.jcu.assessment.studyflow.domain.model.Subject
import java.time.Instant

/** One answered question from the student's history. Only what the rules need - nothing personal. */
data class AnswerOutcome(val categoryId: Int, val isCorrect: Boolean, val answeredAt: Instant)

enum class RecommendationBasis {
    /** Not enough answers yet: a neutral starting suggestion. */
    INTRODUCTORY,
    /** Based on all recent answers across subjects. */
    OVERALL_HISTORY,
    /** Based on recent answers in one subject. */
    SUBJECT_HISTORY
}

data class DifficultyAdvice(
    val difficulty: Difficulty,
    val basis: RecommendationBasis,
    val answeredCount: Int,
    /** Whole-number accuracy (rounded DOWN so it always agrees with the thresholds); null for introductory advice. */
    val accuracyPercent: Int?,
    /** Plain-language reason shown to the student. */
    val explanation: String
)

data class AdaptiveRecommendation(
    val overall: DifficultyAdvice,
    val perSubject: Map<Int, DifficultyAdvice>,
    val suggestedSubject: Subject,
    val subjectExplanation: String,
    /** True when [suggestedSubject] is the weakest recent subject and is below the revision threshold. */
    val needsExtraRevision: Boolean
) {
    fun adviceFor(subject: Subject): DifficultyAdvice = perSubject[subject.id] ?: overall
}

/**
 * Transparent, rule-based recommender. No machine learning, no network, no personal data:
 * the same input always gives the same output.
 *
 * Difficulty rules (applied to RECENT answers only):
 *   accuracy < 50%         -> Easy
 *   50% <= accuracy < 80%  -> Medium
 *   accuracy >= 80%        -> Hard
 *
 * A recommendation is only made from history when there is enough data
 * ([minOverallAnswers] overall, [minSubjectAnswers] for a single subject). Otherwise the student gets
 * a neutral introductory suggestion (Medium) and is told why.
 *
 * Fairness: the wording talks about "recent answers", never about ability, and every level can be
 * overridden by the student.
 */
class DifficultyRecommender(
    private val minOverallAnswers: Int = MIN_OVERALL_ANSWERS,
    private val minSubjectAnswers: Int = MIN_SUBJECT_ANSWERS,
    private val recentWindow: Int = RECENT_WINDOW
) {

    fun recommend(outcomes: List<AnswerOutcome>, subjects: List<Subject>): AdaptiveRecommendation {
        require(subjects.isNotEmpty()) { "At least one subject is required" }

        // Newest first, limited to the recent window. Tie-break on category id keeps it deterministic.
        val recent = outcomes
            .sortedWith(compareByDescending<AnswerOutcome> { it.answeredAt }.thenBy { it.categoryId })
            .take(recentWindow)

        val overall = overallAdvice(recent)
        val perSubject = subjects.associate { subject ->
            subject.id to subjectAdvice(subject, recent.filter { it.categoryId == subject.id }, overall)
        }

        // Weakest subject among those with enough recent data (lowest accuracy; ties: more answers, then lower id).
        val ranked = subjects
            .map { it to recent.filter { o -> o.categoryId == it.id } }
            .filter { (_, list) -> list.size >= minSubjectAnswers }
            .map { (subject, list) -> Triple(subject, list.size, floorPercent(list.count { it.isCorrect }, list.size)) }
            .sortedWith(compareBy<Triple<Subject, Int, Int>> { it.third }.thenByDescending { it.second }.thenBy { it.first.id })
        val weakest = ranked.firstOrNull()

        return if (weakest != null && weakest.third < HARD_THRESHOLD) {
            AdaptiveRecommendation(
                overall = overall,
                perSubject = perSubject,
                suggestedSubject = weakest.first,
                subjectExplanation = "Your recent accuracy in ${weakest.first.name} is ${weakest.third}% " +
                    "(${weakest.second} recent answers), the lowest of your subjects. A little extra revision here can help.",
                needsExtraRevision = true
            )
        } else {
            val leastPractised = subjects.minWith(
                compareBy<Subject> { s -> recent.count { it.categoryId == s.id } }
            )
            val reason = if (weakest == null) {
                "Try ${leastPractised.name} to build up your history. " +
                    "Suggestions get more personal after a few quizzes."
            } else {
                "You are doing well across your subjects. ${leastPractised.name} has had the least practice recently."
            }
            AdaptiveRecommendation(overall, perSubject, leastPractised, reason, needsExtraRevision = false)
        }
    }

    private fun overallAdvice(recent: List<AnswerOutcome>): DifficultyAdvice {
        if (recent.size < minOverallAnswers) {
            val needed = minOverallAnswers - recent.size
            return DifficultyAdvice(
                difficulty = Difficulty.MEDIUM,
                basis = RecommendationBasis.INTRODUCTORY,
                answeredCount = recent.size,
                accuracyPercent = null,
                explanation = "Medium is a neutral place to start. Answer $needed more question" +
                    "${if (needed == 1) "" else "s"} and StudyFlow can base suggestions on your results."
            )
        }
        val percent = floorPercent(recent.count { it.isCorrect }, recent.size)
        return DifficultyAdvice(
            difficulty = difficultyFor(percent),
            basis = RecommendationBasis.OVERALL_HISTORY,
            answeredCount = recent.size,
            accuracyPercent = percent,
            explanation = explain("your last ${recent.size} answers", percent)
        )
    }

    private fun subjectAdvice(subject: Subject, list: List<AnswerOutcome>, overall: DifficultyAdvice): DifficultyAdvice {
        if (list.size < minSubjectAnswers) {
            // Not enough in this subject: fall back to the overall advice and say so.
            return overall.copy(
                explanation = "You have only ${list.size} recent answer${if (list.size == 1) "" else "s"} in ${subject.name}, " +
                    "so this suggestion uses ${if (overall.basis == RecommendationBasis.INTRODUCTORY) "a neutral start" else "your overall results"}. " +
                    "Reason: ${overall.explanation}"
            )
        }
        val percent = floorPercent(list.count { it.isCorrect }, list.size)
        return DifficultyAdvice(
            difficulty = difficultyFor(percent),
            basis = RecommendationBasis.SUBJECT_HISTORY,
            answeredCount = list.size,
            accuracyPercent = percent,
            explanation = explain("your last ${list.size} ${subject.name} answers", percent)
        )
    }

    private fun explain(basisText: String, percent: Int): String {
        val level = difficultyFor(percent).label
        return "You answered $percent% of $basisText correctly, so $level is suggested. " +
            "This is only a suggestion based on recent answers - you can choose any level."
    }

    companion object {
        const val MIN_OVERALL_ANSWERS = 10
        const val MIN_SUBJECT_ANSWERS = 5
        const val RECENT_WINDOW = 50
        const val EASY_BELOW = 50
        const val HARD_THRESHOLD = 80

        /** The three rules from the brief, as one pure function. */
        fun difficultyFor(accuracyPercent: Int): Difficulty = when {
            accuracyPercent < EASY_BELOW -> Difficulty.EASY
            accuracyPercent < HARD_THRESHOLD -> Difficulty.MEDIUM
            else -> Difficulty.HARD
        }

        /** Floor, not round: 79.6% must count as 79% (Medium), never as 80% (Hard). */
        fun floorPercent(correct: Int, total: Int): Int =
            if (total <= 0) 0 else Math.floorDiv(correct * 100, total)
    }
}
