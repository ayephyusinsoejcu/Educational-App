package au.edu.jcu.assessment.studyflow.data.remote

import au.edu.jcu.assessment.studyflow.data.remote.dto.JamendoResponseDto
import au.edu.jcu.assessment.studyflow.data.remote.dto.QuoteDto
import au.edu.jcu.assessment.studyflow.data.remote.dto.TriviaResponseDto
import retrofit2.http.GET
import retrofit2.http.Query

/** Base URL: https://opentdb.com/ */
interface OpenTriviaApi {
    /**
     * Example: api.php?amount=10&category=18&difficulty=easy&type=multiple
     * (documented at https://opentdb.com/api_config.php). Max 50 questions per call.
     */
    @GET("api.php")
    suspend fun getQuestions(
        @Query("amount") amount: Int,
        @Query("category") category: Int,
        @Query("difficulty") difficulty: String,
        @Query("type") type: String = "multiple"
    ): TriviaResponseDto
}

/** Base URL: https://dummyjson.com/ */
interface QuoteApi {
    @GET("quotes/random")
    suspend fun getRandomQuote(): QuoteDto
}

/** Base URL: https://api.jamendo.com/v3.0/  (requires a free client id, see README). */
interface JamendoApi {
    @GET("tracks/")
    suspend fun getTracks(
        @Query("client_id") clientId: String,
        @Query("format") format: String = "json",
        @Query("limit") limit: Int = 20,
        @Query("tags") tags: String = "lofi",
        @Query("audioformat") audioFormat: String = "mp32",
        @Query("order") order: String = "popularity_week"
    ): JamendoResponseDto
}
