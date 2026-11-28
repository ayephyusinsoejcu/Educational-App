package au.edu.jcu.assessment.studyflow.fakes

import au.edu.jcu.assessment.studyflow.data.remote.OpenTriviaApi
import au.edu.jcu.assessment.studyflow.data.remote.dto.TriviaQuestionDto
import au.edu.jcu.assessment.studyflow.data.remote.dto.TriviaResponseDto
import au.edu.jcu.assessment.studyflow.domain.model.Question

/** A controllable stand-in for the Open Trivia DB: tests decide exactly what it returns or which error it throws. */
class FakeOpenTriviaApi : OpenTriviaApi {
    var response: TriviaResponseDto? = null
    var failure: Throwable? = null
    var calls = 0

    fun respondWith(questions: List<Question>, code: Int = 0) {
        failure = null
        response = TriviaResponseDto(
            responseCode = code,
            results = questions.map {
                TriviaQuestionDto(
                    type = "multiple", difficulty = it.difficulty.apiValue, category = "Test",
                    question = it.text, correctAnswer = it.correctAnswer, incorrectAnswers = it.incorrectAnswers
                )
            }
        )
    }

    override suspend fun getQuestions(amount: Int, category: Int, difficulty: String, type: String): TriviaResponseDto {
        calls++
        failure?.let { throw it }
        return response ?: error("FakeOpenTriviaApi has no response configured")
    }
}
