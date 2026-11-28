package au.edu.jcu.assessment.studyflow.data.remote

import au.edu.jcu.assessment.studyflow.data.remote.dto.JamendoTrackDto
import au.edu.jcu.assessment.studyflow.data.remote.dto.TriviaQuestionDto
import au.edu.jcu.assessment.studyflow.domain.logic.HtmlEntityDecoder
import au.edu.jcu.assessment.studyflow.domain.logic.QuestionIds
import au.edu.jcu.assessment.studyflow.domain.model.Difficulty
import au.edu.jcu.assessment.studyflow.domain.model.LofiTrack
import au.edu.jcu.assessment.studyflow.domain.model.Question

/**
 * Converts one API question into a domain [Question], decoding HTML entities.
 * Returns null for malformed entries (missing text, no wrong answers, unknown difficulty...),
 * so a single bad record never breaks a whole quiz.
 */
fun TriviaQuestionDto.toDomain(requestedCategoryId: Int): Question? {
    val rawQuestion = question?.takeIf { it.isNotBlank() } ?: return null
    val rawCorrect = correctAnswer?.takeIf { it.isNotBlank() } ?: return null
    val wrong = incorrectAnswers.orEmpty().filter { it.isNotBlank() }
    if (wrong.isEmpty()) return null
    val level = Difficulty.fromApi(difficulty) ?: return null

    val text = HtmlEntityDecoder.decode(rawQuestion)
    val correct = HtmlEntityDecoder.decode(rawCorrect)
    val incorrect = wrong.map { HtmlEntityDecoder.decode(it) }.distinct().filter { it != correct }
    if (incorrect.isEmpty()) return null

    return Question(
        id = QuestionIds.of(requestedCategoryId, level, text),
        text = text,
        categoryId = requestedCategoryId,
        difficulty = level,
        correctAnswer = correct,
        incorrectAnswers = incorrect
    )
}

fun JamendoTrackDto.toDomain(): LofiTrack? {
    val url = audio?.takeIf { it.startsWith("https://") } ?: return null // cleartext http is blocked on modern Android
    val trackId = id ?: return null
    return LofiTrack(
        id = trackId,
        title = name?.takeIf { it.isNotBlank() } ?: "Untitled",
        artist = artistName?.takeIf { it.isNotBlank() } ?: "Unknown artist",
        audioUrl = url,
        durationSeconds = duration ?: 0,
        licenseUrl = licenseUrl,
        pageUrl = shareUrl
    )
}
