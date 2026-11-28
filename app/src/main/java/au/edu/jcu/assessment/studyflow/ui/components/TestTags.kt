package au.edu.jcu.assessment.studyflow.ui.components

/** Stable identifiers used by Compose UI tests (and nothing else). */
object TestTags {
    const val HOME_SCREEN = "home_screen"
    const val LEARN_SCREEN = "learn_screen"
    const val PROGRESS_SCREEN = "progress_screen"
    const val SETTINGS_SCREEN = "settings_screen"
    const val QUIZ_SCREEN = "quiz_screen"
    const val RESULTS_SCREEN = "results_screen"
    const val REVISION_SCREEN = "revision_screen"
    const val START_QUIZ = "start_quiz"
    const val QUESTION_TEXT = "question_text"
    const val NEXT_BUTTON = "next_button"
    const val FEEDBACK = "answer_feedback"
    const val FLASHCARD = "flashcard"
    const val EMPTY_STATE = "empty_state"
    const val ERROR_STATE = "error_state"
    fun answerOption(text: String) = "answer_$text"
    fun subject(id: Int) = "subject_$id"
    fun difficulty(label: String) = "difficulty_$label"
}
