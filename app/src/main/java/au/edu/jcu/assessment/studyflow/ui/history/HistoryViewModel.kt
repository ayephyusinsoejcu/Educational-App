package au.edu.jcu.assessment.studyflow.ui.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import au.edu.jcu.assessment.studyflow.domain.model.QuizSessionSummary
import au.edu.jcu.assessment.studyflow.domain.repository.QuizRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

data class HistoryUiState(val isLoading: Boolean = true, val sessions: List<QuizSessionSummary> = emptyList())

class HistoryViewModel(quizRepository: QuizRepository) : ViewModel() {
    val uiState: StateFlow<HistoryUiState> = quizRepository.observeHistory()
        .map { HistoryUiState(isLoading = false, sessions = it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HistoryUiState())
}
