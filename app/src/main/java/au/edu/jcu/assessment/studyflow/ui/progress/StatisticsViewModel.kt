package au.edu.jcu.assessment.studyflow.ui.progress

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import au.edu.jcu.assessment.studyflow.domain.model.LearningStatistics
import au.edu.jcu.assessment.studyflow.domain.model.StatsPeriod
import au.edu.jcu.assessment.studyflow.domain.repository.StatisticsRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

data class StatisticsUiState(
    val period: StatsPeriod = StatsPeriod.WEEK,
    val isLoading: Boolean = true,
    val statistics: LearningStatistics? = null
)

/** Switching the filter restarts the database query; Room keeps the numbers live afterwards. */
@OptIn(ExperimentalCoroutinesApi::class)
class StatisticsViewModel(private val repository: StatisticsRepository) : ViewModel() {

    private val period = MutableStateFlow(StatsPeriod.WEEK)

    val uiState: StateFlow<StatisticsUiState> = period
        .flatMapLatest { p -> repository.observeStatistics(p).map { StatisticsUiState(p, false, it) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StatisticsUiState())

    fun selectPeriod(newPeriod: StatsPeriod) {
        period.value = newPeriod
    }
}
