package au.edu.jcu.assessment.studyflow.data.remote

import au.edu.jcu.assessment.studyflow.domain.model.Difficulty
import au.edu.jcu.assessment.studyflow.domain.model.Question
import au.edu.jcu.assessment.studyflow.domain.time.MonotonicClock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import com.google.gson.stream.MalformedJsonException
import retrofit2.HttpException
import java.io.EOFException
import java.io.IOException

/** Every way a download can end, as a value. The repository decides what each one means for the student. */
sealed interface QuestionFetchResult {
    data class Success(val questions: List<Question>) : QuestionFetchResult
    /** API response_code 1: not enough questions for this category/difficulty/amount. Also used for an empty list. */
    data object NoResults : QuestionFetchResult
    /** API response_code 5 or HTTP 429: too many requests (limit: 1 per IP every 5 seconds). */
    data object RateLimited : QuestionFetchResult
    /** No internet, DNS failure, timeout... */
    data class NetworkError(val cause: Throwable?) : QuestionFetchResult
    data class ServerError(val httpCode: Int) : QuestionFetchResult
    /** Malformed JSON, null body, unexpected response_code (2, 3, 4) or no usable questions. */
    data object InvalidResponse : QuestionFetchResult
}

/**
 * Talks to the Open Trivia DB and converts every outcome into a [QuestionFetchResult].
 *
 * Rate limit: the documentation allows one request per IP every 5 seconds, so this class waits
 * (inside a Mutex, so concurrent callers queue up) until [minIntervalMillis] has passed since the last request.
 */
class QuizRemoteDataSource(
    private val api: OpenTriviaApi,
    private val clock: MonotonicClock,
    private val minIntervalMillis: Long = MIN_INTERVAL_MILLIS
) {
    private val mutex = Mutex()
    private var lastRequestAt: Long? = null

    suspend fun fetchQuestions(categoryId: Int, difficulty: Difficulty, amount: Int): QuestionFetchResult =
        mutex.withLock {
            waitForRateLimitWindow()
            lastRequestAt = clock.elapsedRealtimeMillis()
            try {
                val response = api.getQuestions(
                    amount = amount.coerceIn(1, MAX_AMOUNT),
                    category = categoryId,
                    difficulty = difficulty.apiValue
                )
                interpret(response.responseCode, response.results, categoryId)
            } catch (e: CancellationException) {
                throw e // never swallow coroutine cancellation
            } catch (e: HttpException) {
                if (e.code() == 429) QuestionFetchResult.RateLimited else QuestionFetchResult.ServerError(e.code())
            } catch (e: MalformedJsonException) {
                // Gson reports broken JSON as an IOException subclass, so it must be caught BEFORE IOException,
                // otherwise a bad response would be mistaken for "no internet".
                QuestionFetchResult.InvalidResponse
            } catch (e: EOFException) {
                QuestionFetchResult.InvalidResponse // empty or cut-off body
            } catch (e: IOException) {
                QuestionFetchResult.NetworkError(e)
            } catch (e: RuntimeException) {
                // Gson parse errors, or Retrofit's null-body NullPointerException
                QuestionFetchResult.InvalidResponse
            }
        }

    private fun interpret(
        code: Int?,
        results: List<au.edu.jcu.assessment.studyflow.data.remote.dto.TriviaQuestionDto>?,
        categoryId: Int
    ): QuestionFetchResult = when (code) {
        0 -> {
            val questions = results.orEmpty().mapNotNull { it.toDomain(categoryId) }.distinctBy { it.id }
            when {
                questions.isNotEmpty() -> QuestionFetchResult.Success(questions)
                results.isNullOrEmpty() -> QuestionFetchResult.NoResults
                else -> QuestionFetchResult.InvalidResponse
            }
        }
        1 -> QuestionFetchResult.NoResults
        5 -> QuestionFetchResult.RateLimited
        else -> QuestionFetchResult.InvalidResponse // 2 = invalid parameter, 3/4 = token problems, or null
    }

    private suspend fun waitForRateLimitWindow() {
        val last = lastRequestAt ?: return
        val wait = minIntervalMillis - (clock.elapsedRealtimeMillis() - last)
        if (wait > 0) delay(wait)
    }

    companion object {
        const val MIN_INTERVAL_MILLIS = 5_000L
        const val MAX_AMOUNT = 50
    }
}
