package au.edu.jcu.assessment.studyflow.ui.results

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import au.edu.jcu.assessment.studyflow.domain.model.QuizResultDetail
import au.edu.jcu.assessment.studyflow.domain.repository.QuizRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface ResultsUiState {
    data object Loading : ResultsUiState
    data object NotFound : ResultsUiState
    data class Loaded(val detail: QuizResultDetail) : ResultsUiState
}

/** Loads a saved quiz (by id) from Room, so results survive rotation and app restarts. */
class ResultsViewModel(
    private val sessionId: Long,
    private val quizRepository: QuizRepository
) : ViewModel() {
    private val _uiState = MutableStateFlow<ResultsUiState>(ResultsUiState.Loading)
    val uiState: StateFlow<ResultsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val detail = quizRepository.getQuizResult(sessionId)
            _uiState.value = if (detail == null) ResultsUiState.NotFound else ResultsUiState.Loaded(detail)
        }
    }
}
