package au.edu.jcu.assessment.studyflow.fakes

import au.edu.jcu.assessment.studyflow.domain.logic.QuestionIds
import au.edu.jcu.assessment.studyflow.domain.model.AnsweredQuestion
import au.edu.jcu.assessment.studyflow.domain.model.CompletedQuiz
import au.edu.jcu.assessment.studyflow.domain.model.Difficulty
import au.edu.jcu.assessment.studyflow.domain.model.Question
import au.edu.jcu.assessment.studyflow.domain.model.Subjects
import java.time.Instant

/** Controlled test data. No live API is ever used by the tests. */
object TestData {
    fun question(
        text: String,
        correct: String = "Right",
        wrong: List<String> = listOf("Wrong A", "Wrong B", "Wrong C"),
        categoryId: Int = Subjects.InformationTechnology.id,
        difficulty: Difficulty = Difficulty.EASY
    ) = Question(
        id = QuestionIds.of(categoryId, difficulty, text),
        text = text, categoryId = categoryId, difficulty = difficulty,
        correctAnswer = correct, incorrectAnswers = wrong
    )

    /** Three questions with distinct, easy-to-find answer texts. */
    val threeQuestions: List<Question> = listOf(
        question("What does CPU stand for?", correct = "Central Processing Unit", wrong = listOf("Computer Personal Unit", "Central Program Utility", "Core Processing Usage")),
        question("Which language runs on the JVM?", correct = "Kotlin", wrong = listOf("Swift", "Rust", "Go")),
        question("What is 2 + 2 in binary?", correct = "100", wrong = listOf("10", "11", "101"))
    )

    fun completedQuiz(
        answers: List<Pair<Question, Boolean>>,
        completedAt: Instant = Instant.parse("2026-11-27T02:00:00Z"),
        categoryId: Int = Subjects.InformationTechnology.id,
        difficulty: Difficulty = Difficulty.EASY,
        durationSeconds: Long = 75
    ) = CompletedQuiz(
        categoryId = categoryId,
        categoryName = Subjects.nameFor(categoryId),
        difficulty = difficulty,
        completedAt = completedAt,
        durationSeconds = durationSeconds,
        answers = answers.map { (q, correct) ->
            AnsweredQuestion(q, if (correct) q.correctAnswer else q.incorrectAnswers.first(), correct)
        }
    )
}
