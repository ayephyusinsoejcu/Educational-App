package au.edu.jcu.assessment.studyflow.ui.calendar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import au.edu.jcu.assessment.studyflow.domain.model.CalendarEvent
import au.edu.jcu.assessment.studyflow.domain.model.JcuTrimesters
import au.edu.jcu.assessment.studyflow.domain.model.TrimesterInfo
import au.edu.jcu.assessment.studyflow.domain.repository.CalendarRepository
import au.edu.jcu.assessment.studyflow.ui.components.formatMonthYear
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.Clock
import java.time.LocalDate

data class MonthGroup(val title: String, val events: List<CalendarEvent>)

data class CalendarUiState(
    val isLoading: Boolean = true,
    val trimesters: List<TrimesterInfo> = JcuTrimesters.all,
    val selected: TrimesterInfo = JcuTrimesters.all.last(),
    val months: List<MonthGroup> = emptyList()
)

/** The Assessment 1 academic calendar, now driven by real dates stored in Room. */
class CalendarViewModel(
    calendarRepository: CalendarRepository,
    private val clock: Clock
) : ViewModel() {

    private val chosenCode = MutableStateFlow<String?>(null)

    val uiState: StateFlow<CalendarUiState> = combine(calendarRepository.observeEvents(), chosenCode) { events, chosen ->
        val today = LocalDate.now(clock)
        val selected = chosen?.let { JcuTrimesters.byCode(it) } ?: defaultTrimester(events, today)
        val months = events
            .filter { it.trimesterCode == selected.code }
            .sortedWith(compareBy({ it.startDate }, { it.id }))
            .groupBy { it.startDate.withDayOfMonth(1) }
            .map { (month, list) -> MonthGroup(formatMonthYear(month), list) }
        CalendarUiState(isLoading = false, selected = selected, months = months)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CalendarUiState())

    fun selectTrimester(code: String) {
        chosenCode.value = code
    }

    /** The trimester that is running today, else the next one, else the last one. */
    private fun defaultTrimester(events: List<CalendarEvent>, today: LocalDate): TrimesterInfo {
        val ranges = JcuTrimesters.all.mapNotNull { info ->
            val list = events.filter { it.trimesterCode == info.code }
            if (list.isEmpty()) null else Triple(info, list.minOf { it.startDate }, list.maxOf { it.endDate })
        }
        return ranges.firstOrNull { (_, start, end) -> !today.isBefore(start) && !today.isAfter(end) }?.first
            ?: ranges.firstOrNull { (_, start, _) -> start.isAfter(today) }?.first
            ?: JcuTrimesters.all.last()
    }
}
