package au.edu.jcu.assessment.studyflow.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import au.edu.jcu.assessment.studyflow.domain.model.DefaultDifficulty
import au.edu.jcu.assessment.studyflow.domain.model.ThemeMode
import au.edu.jcu.assessment.studyflow.domain.model.UserSettings
import au.edu.jcu.assessment.studyflow.domain.repository.LearningHistoryRepository
import au.edu.jcu.assessment.studyflow.domain.repository.SettingsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SettingsUiState(
    val settings: UserSettings = UserSettings(),
    val isDeleting: Boolean = false,
    /** One-off result message shown after deleting history. */
    val message: String? = null
)

class SettingsViewModel(
    private val settingsRepository: SettingsRepository,
    private val learningHistoryRepository: LearningHistoryRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        settingsRepository.settings
            .onEach { s -> _uiState.update { it.copy(settings = s) } }
            .launchIn(viewModelScope)
    }

    fun setThemeMode(mode: ThemeMode) = change { it.copy(themeMode = mode) }
    fun setDefaultDifficulty(mode: DefaultDifficulty) = change { it.copy(defaultDifficulty = mode) }
    fun setQuestionCount(count: Int) = change { it.copy(questionCount = count.coerceIn(UserSettings.QUESTION_COUNT_RANGE)) }
    fun setDailyGoal(goal: Int) = change { it.copy(dailyGoal = goal.coerceIn(UserSettings.DAILY_GOAL_RANGE)) }
    fun setShowQuizTimer(show: Boolean) = change { it.copy(showQuizTimer = show) }
    fun setFocusMinutes(minutes: Int) = change { it.copy(focusMinutes = minutes) }
    fun setBreakMinutes(minutes: Int) = change { it.copy(breakMinutes = minutes) }

    private fun change(transform: (UserSettings) -> UserSettings) {
        viewModelScope.launch { settingsRepository.update(transform) }
    }

    /** Called only after the student confirms in the dialog. Deletes in one database transaction. */
    fun deleteLearningHistory() {
        if (_uiState.value.isDeleting) return
        _uiState.update { it.copy(isDeleting = true, message = null) }
        viewModelScope.launch {
            try {
                learningHistoryRepository.deleteAllLearningHistory()
                _uiState.update { it.copy(isDeleting = false, message = "Your learning history was deleted from this device.") }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(isDeleting = false, message = "Something went wrong and nothing was deleted. Please try again.") }
            }
        }
    }

    fun dismissMessage() = _uiState.update { it.copy(message = null) }
}
