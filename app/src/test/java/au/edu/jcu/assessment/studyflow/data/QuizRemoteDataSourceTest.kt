package au.edu.jcu.assessment.studyflow.data

import au.edu.jcu.assessment.studyflow.data.remote.OpenTriviaApi
import au.edu.jcu.assessment.studyflow.data.remote.QuestionFetchResult
import au.edu.jcu.assessment.studyflow.data.remote.QuizRemoteDataSource
import au.edu.jcu.assessment.studyflow.domain.model.Difficulty
import au.edu.jcu.assessment.studyflow.fakes.FakeMonotonicClock
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

/**
 * API failure handling, tested against a local MockWebServer: no live API and no internet needed,
 * so results are deterministic.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class QuizRemoteDataSourceTest {

    private lateinit var server: MockWebServer
    private lateinit var api: OpenTriviaApi
    private lateinit var dataSource: QuizRemoteDataSource

    @Before fun setUp() {
        server = MockWebServer()
        server.start()
        api = Retrofit.Builder()
            .baseUrl(server.url("/"))
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(OpenTriviaApi::class.java)
        dataSource = QuizRemoteDataSource(api, FakeMonotonicClock(), minIntervalMillis = 0)
    }

    @After fun tearDown() {
        runCatching { server.shutdown() }
    }

    private fun q(question: String, correct: String, vararg wrong: String, difficulty: String = "easy") =
        """{"type":"multiple","difficulty":"$difficulty","category":"Science: Computers","question":"$question",""" +
            """"correct_answer":"$correct","incorrect_answers":[${wrong.joinToString(",") { "\"$it\"" }}]}"""

    private fun body(code: Int, vararg questions: String) =
        """{"response_code":$code,"results":[${questions.joinToString(",")}]}"""

    private fun enqueueJson(json: String, httpCode: Int = 200) {
        server.enqueue(MockResponse().setResponseCode(httpCode).setBody(json).addHeader("Content-Type", "application/json"))
    }

    private fun fetch(amount: Int = 10) = runBlocking { dataSource.fetchQuestions(18, Difficulty.EASY, amount) }

    @Test fun `success returns decoded questions and sends the documented query`() {
        enqueueJson(body(0,
            q("What does &quot;RAM&quot; mean?", "Random Access Memory", "Read Access Memory", "Run All Modules", "Real Active Memory"),
            q("Who wrote &#039;Kotlin&#039;?", "JetBrains", "Google", "Oracle", "Apple")
        ))
        val result = fetch(amount = 2)

        assertTrue(result is QuestionFetchResult.Success)
        val questions = (result as QuestionFetchResult.Success).questions
        assertEquals(2, questions.size)
        assertEquals("What does \"RAM\" mean?", questions[0].text)
        assertEquals("Who wrote 'Kotlin'?", questions[1].text)

        val request = server.takeRequest(1, TimeUnit.SECONDS)!!
        assertEquals("/api.php", request.requestUrl!!.encodedPath)
        assertEquals("2", request.requestUrl!!.queryParameter("amount"))
        assertEquals("18", request.requestUrl!!.queryParameter("category"))
        assertEquals("easy", request.requestUrl!!.queryParameter("difficulty"))
        assertEquals("multiple", request.requestUrl!!.queryParameter("type"))
    }

    @Test fun `amount is limited to the API maximum of 50`() {
        enqueueJson(body(0, q("Q?", "A", "B", "C", "D")))
        fetch(amount = 80)
        assertEquals("50", server.takeRequest(1, TimeUnit.SECONDS)!!.requestUrl!!.queryParameter("amount"))
    }

    @Test fun `response code 1 means no results`() {
        enqueueJson(body(1))
        assertEquals(QuestionFetchResult.NoResults, fetch())
    }

    @Test fun `empty results with response code 0 is treated as no results`() {
        enqueueJson(body(0))
        assertEquals(QuestionFetchResult.NoResults, fetch())
    }

    @Test fun `response code 5 means rate limited`() {
        enqueueJson(body(5))
        assertEquals(QuestionFetchResult.RateLimited, fetch())
    }

    @Test fun `HTTP 429 means rate limited`() {
        enqueueJson("{}", httpCode = 429)
        assertEquals(QuestionFetchResult.RateLimited, fetch())
    }

    @Test fun `invalid parameter code 2 is an invalid response`() {
        enqueueJson(body(2))
        assertEquals(QuestionFetchResult.InvalidResponse, fetch())
    }

    @Test fun `HTTP 500 is a server error with its code`() {
        enqueueJson("oops", httpCode = 500)
        assertEquals(QuestionFetchResult.ServerError(500), fetch())
    }

    @Test fun `malformed JSON is an invalid response`() {
        enqueueJson("{ this is not json")
        assertEquals(QuestionFetchResult.InvalidResponse, fetch())
    }

    @Test fun `an empty body is an invalid response`() {
        enqueueJson("")
        assertEquals(QuestionFetchResult.InvalidResponse, fetch())
    }

    @Test fun `a response where every question is malformed is invalid`() {
        enqueueJson(body(0, """{"question":"","correct_answer":"x","incorrect_answers":[],"difficulty":"easy"}"""))
        assertEquals(QuestionFetchResult.InvalidResponse, fetch())
    }

    @Test fun `no connection is a network error`() {
        server.shutdown() // nothing is listening any more, like being offline
        assertTrue(fetch() is QuestionFetchResult.NetworkError)
    }

    @Test fun `requests are spaced at least 5 seconds apart`() = runTest {
        enqueueJson(body(0, q("One?", "A", "B", "C", "D")))
        enqueueJson(body(0, q("Two?", "A", "B", "C", "D")))
        val limited = QuizRemoteDataSource(api, FakeMonotonicClock(), minIntervalMillis = 5_000)

        limited.fetchQuestions(18, Difficulty.EASY, 1)
        val before = testScheduler.currentTime
        limited.fetchQuestions(18, Difficulty.EASY, 1)

        assertTrue("second request should have waited 5s", testScheduler.currentTime - before >= 5_000)
    }
}
