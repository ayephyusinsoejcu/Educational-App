package au.edu.jcu.assessment.studyflow.ui.learn

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import au.edu.jcu.assessment.studyflow.domain.logic.AdaptiveRecommendation
import au.edu.jcu.assessment.studyflow.domain.model.DefaultDifficulty
import au.edu.jcu.assessment.studyflow.domain.model.Difficulty
import au.edu.jcu.assessment.studyflow.domain.model.Subject
import au.edu.jcu.assessment.studyflow.domain.model.Subjects
import au.edu.jcu.assessment.studyflow.domain.model.UserSettings
import au.edu.jcu.assessment.studyflow.domain.repository.QuizRepository
import au.edu.jcu.assessment.studyflow.domain.repository.RecommendationRepository
import au.edu.jcu.assessment.studyflow.domain.repository.SettingsRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

data class LearnUiState(
    val isLoading: Boolean = true,
    val subjects: List<Subject> = Subjects.all,
    val selectedSubject: Subject = Subjects.InformationTechnology,
    val difficulty: Difficulty = Difficulty.MEDIUM,
    val recommendedDifficulty: Difficulty = Difficulty.MEDIUM,
    /** True when the chosen level differs from the suggestion (student's own choice or fixed default). */
    val differsFromSuggestion: Boolean = false,
    val difficultyExplanation: String = "",
    val suggestedSubject: Subject? = null,
    val subjectExplanation: String = "",
    val needsExtraRevision: Boolean = false,
    val questionCount: Int = 10,
    val practiseSavedOnly: Boolean = false,
    val savedQuestionCount: Int = 0
)

/** What the student has tapped so far. null = "no choice yet, use the default". */
private data class Choices(
    val subjectId: Int? = null,
    val difficulty: Difficulty? = null,
    val questionCount: Int? = null,
    val savedOnly: Boolean = false
)

/**
 * Combines settings (defaults), the adaptive recommendation and the student's own taps.
 * The student can override every recommended value, and the reason for each suggestion stays visible.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class LearnViewModel(
    settingsRepository: SettingsRepository,
    recommendationRepository: RecommendationRepository,
    private val quizRepository: QuizRepository
) : ViewModel() {

    private val choices = MutableStateFlow(Choices())

    val uiState: StateFlow<LearnUiState> = combine(
        settingsRepository.settings,
        recommendationRepository.observeRecommendation(),
        choices
    ) { settings, recommendation, picked -> buildState(settings, recommendation, picked) }
        .flatMapLatest { partial ->
            // The "saved questions available" count depends on the chosen subject + difficulty.
            quizRepository.observeSavedQuestionCount(partial.selectedSubject.id, partial.difficulty)
                .map { count -> partial.copy(savedQuestionCount = count) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LearnUiState())

    fun selectSubject(subject: Subject) = choices.update { it.copy(subjectId = subject.id) }
    fun selectDifficulty(difficulty: Difficulty) = choices.update { it.copy(difficulty = difficulty) }
    fun useSuggestedDifficulty() = choices.update { it.copy(difficulty = uiState.value.recommendedDifficulty) }
    fun setQuestionCount(count: Int) =
        choices.update { it.copy(questionCount = count.coerceIn(UserSettings.QUESTION_COUNT_RANGE)) }
    fun setPractiseSavedOnly(enabled: Boolean) = choices.update { it.copy(savedOnly = enabled) }

    private fun buildState(settings: UserSettings, rec: AdaptiveRecommendation, picked: Choices): LearnUiState {
        val subject = picked.subjectId?.let { Subjects.byId(it) } ?: rec.suggestedSubject
        val advice = rec.adviceFor(subject)
        val settingDefault = when (settings.defaultDifficulty) {
            DefaultDifficulty.ADAPTIVE -> advice.difficulty
            DefaultDifficulty.EASY -> Difficulty.EASY
            DefaultDifficulty.MEDIUM -> Difficulty.MEDIUM
            DefaultDifficulty.HARD -> Difficulty.HARD
        }
        val difficulty = picked.difficulty ?: settingDefault
        return LearnUiState(
            isLoading = false,
            selectedSubject = subject,
            difficulty = difficulty,
            recommendedDifficulty = advice.difficulty,
            differsFromSuggestion = difficulty != advice.difficulty,
            difficultyExplanation = advice.explanation,
            suggestedSubject = rec.suggestedSubject,
            subjectExplanation = rec.subjectExplanation,
            needsExtraRevision = rec.needsExtraRevision,
            questionCount = picked.questionCount ?: settings.questionCount,
            practiseSavedOnly = picked.savedOnly
        )
    }
}
