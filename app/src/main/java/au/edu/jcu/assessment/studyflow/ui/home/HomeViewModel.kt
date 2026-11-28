package au.edu.jcu.assessment.studyflow.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import au.edu.jcu.assessment.studyflow.domain.logic.AdaptiveRecommendation
import au.edu.jcu.assessment.studyflow.domain.model.CalendarEvent
import au.edu.jcu.assessment.studyflow.domain.repository.CalendarRepository
import au.edu.jcu.assessment.studyflow.domain.repository.MotivationRepository
import au.edu.jcu.assessment.studyflow.domain.repository.RecommendationRepository
import au.edu.jcu.assessment.studyflow.domain.repository.RevisionRepository
import au.edu.jcu.assessment.studyflow.domain.repository.SettingsRepository
import au.edu.jcu.assessment.studyflow.domain.repository.StatisticsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.ChronoUnit

enum class TimeOfDay { MORNING, AFTERNOON, EVENING }

data class ExamInfo(
    val title: String,
    val startDate: LocalDate,
    val endDate: LocalDate,
    val daysUntilStart: Long,
    val isOngoing: Boolean,
    val trimesterCode: String
)

data class MotivationUiState(
    val isLoading: Boolean = true,
    val text: String? = null,
    val author: String? = null,
    val isOnline: Boolean = false
)

data class HomeUiState(
    val isLoading: Boolean = true,
    val timeOfDay: TimeOfDay = TimeOfDay.MORNING,
    val dailyGoal: Int = 0,
    val answeredToday: Int = 0,
    val recommendation: AdaptiveRecommendation? = null,
    val dueFlashcards: Int = 0,
    val nextExam: ExamInfo? = null,
    val motivation: MotivationUiState = MotivationUiState()
) {
    /** 0f..1f, safe when the goal is 0. */
    val goalProgress: Float
        get() = if (dailyGoal <= 0) 0f else (answeredToday.toFloat() / dailyGoal).coerceIn(0f, 1f)
    val goalReached: Boolean get() = dailyGoal > 0 && answeredToday >= dailyGoal
    val remainingToGoal: Int get() = (dailyGoal - answeredToday).coerceAtLeast(0)
}

/**
 * Everything on the Landing Page comes from repositories (Room / DataStore / API):
 * no hard-coded statistics. Several flows are merged with `combine` into one immutable UI state.
 */
class HomeViewModel(
    settingsRepository: SettingsRepository,
    statisticsRepository: StatisticsRepository,
    recommendationRepository: RecommendationRepository,
    revisionRepository: RevisionRepository,
    calendarRepository: CalendarRepository,
    private val motivationRepository: MotivationRepository,
    private val clock: Clock
) : ViewModel() {

    private val motivation = MutableStateFlow(MotivationUiState())

    val uiState: StateFlow<HomeUiState> = combine(
        settingsRepository.settings,
        statisticsRepository.observeQuestionsAnsweredToday(),
        recommendationRepository.observeRecommendation(),
        revisionRepository.observeSummary(),
        calendarRepository.observeNextExam()
    ) { settings, answered, recommendation, revision, exam ->
        HomeUiState(
            isLoading = false,
            timeOfDay = timeOfDay(),
            dailyGoal = settings.dailyGoal,
            answeredToday = answered,
            recommendation = recommendation,
            dueFlashcards = revision.dueToday,
            nextExam = exam?.toExamInfo(LocalDate.now(clock))
        )
    }.combine(motivation) { base, m -> base.copy(motivation = m) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())

    init {
        loadMotivation()
    }

    fun refreshMotivation() = loadMotivation()

    private fun loadMotivation() {
        viewModelScope.launch {
            motivation.value = MotivationUiState(isLoading = true)
            val message = motivationRepository.getDailyMessage()
            motivation.value = MotivationUiState(false, message.text, message.author, message.isOnline)
        }
    }

    private fun timeOfDay(): TimeOfDay {
        val hour = LocalTime.now(clock).hour
        return when {
            hour < 12 -> TimeOfDay.MORNING
            hour < 18 -> TimeOfDay.AFTERNOON
            else -> TimeOfDay.EVENING
        }
    }
}

internal fun CalendarEvent.toExamInfo(today: LocalDate): ExamInfo = ExamInfo(
    title = title,
    startDate = startDate,
    endDate = endDate,
    daysUntilStart = ChronoUnit.DAYS.between(today, startDate),
    isOngoing = !today.isBefore(startDate) && !today.isAfter(endDate),
    trimesterCode = trimesterCode
)
