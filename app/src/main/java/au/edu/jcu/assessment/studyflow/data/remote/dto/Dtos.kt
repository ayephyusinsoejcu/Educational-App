package au.edu.jcu.assessment.studyflow.data.remote.dto

import com.google.gson.annotations.SerializedName

/*
 * DTOs (Data Transfer Objects) mirror the JSON exactly. Every field is nullable because we do not control
 * the server: a missing field must become a handled error, never a crash. They are converted to
 * clean domain models in RemoteMappers.kt.
 */

/** https://opentdb.com/api.php response. */
data class TriviaResponseDto(
    @SerializedName("response_code") val responseCode: Int?,
    @SerializedName("results") val results: List<TriviaQuestionDto>?
)

data class TriviaQuestionDto(
    @SerializedName("type") val type: String?,
    @SerializedName("difficulty") val difficulty: String?,
    @SerializedName("category") val category: String?,
    @SerializedName("question") val question: String?,
    @SerializedName("correct_answer") val correctAnswer: String?,
    @SerializedName("incorrect_answers") val incorrectAnswers: List<String>?
)

/** https://dummyjson.com/quotes/random response (kept from Assessment 1). */
data class QuoteDto(
    @SerializedName("quote") val quote: String?,
    @SerializedName("author") val author: String?
)

/** https://api.jamendo.com/v3.0/tracks response (Creative Commons music catalogue). */
data class JamendoResponseDto(
    @SerializedName("results") val results: List<JamendoTrackDto>?
)

data class JamendoTrackDto(
    @SerializedName("id") val id: String?,
    @SerializedName("name") val name: String?,
    @SerializedName("artist_name") val artistName: String?,
    @SerializedName("duration") val duration: Int?,
    @SerializedName("audio") val audio: String?,
    @SerializedName("shareurl") val shareUrl: String?,
    @SerializedName("license_ccurl") val licenseUrl: String?
)
