package au.edu.jcu.assessment.studyflow.ui.timer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import au.edu.jcu.assessment.studyflow.domain.repository.SettingsRepository
import au.edu.jcu.assessment.studyflow.domain.repository.StudySessionRepository
import au.edu.jcu.assessment.studyflow.domain.time.MonotonicClock
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class TimerMode(val label: String) { FOCUS("Focus"), BREAK("Break") }

data class TimerUiState(
    val mode: TimerMode = TimerMode.FOCUS,
    val focusMinutes: Int = 25,
    val breakMinutes: Int = 5,
    val remainingMillis: Long = 25 * 60_000L,
    val isRunning: Boolean = false,
    val completedFocusSessions: Int = 0,
    /** Set when a countdown just reached zero, so the UI can show a gentle "session complete" message. */
    val lastCompletedMode: TimerMode? = null
) {
    val totalMillis: Long get() = (if (mode == TimerMode.FOCUS) focusMinutes else breakMinutes) * 60_000L
    val remainingSeconds: Long get() = (remainingMillis + 999) / 1000
    /** 0f (just started) .. 1f (finished). */
    val progress: Float get() = if (totalMillis <= 0) 0f else (1f - remainingMillis.toFloat() / totalMillis).coerceIn(0f, 1f)
}

/**
 * The Assessment 1 focus timer, kept and improved:
 *  - still uses a deadline on a monotonic clock, so the countdown stays accurate
 *  - durations now come from persisted Settings
 *  - every COMPLETED focus session is saved to Room and counts towards "total study time" on the Progress screen
 * It is scoped to the Activity (not a single screen), so the timer keeps running while you navigate.
 */
class TimerViewModel(
    private val settingsRepository: SettingsRepository,
    private val studySessionRepository: StudySessionRepository,
    private val clock: MonotonicClock,
    private val tickMillis: Long = 100L
) : ViewModel() {

    private val _uiState = MutableStateFlow(TimerUiState())
    val uiState: StateFlow<TimerUiState> = _uiState.asStateFlow()

    private var tickJob: Job? = null
    private var deadline = 0L

    init {
        viewModelScope.launch {
            settingsRepository.settings
                .map { it.focusMinutes to it.breakMinutes }
                .distinctUntilChanged()
                .collect { (focus, rest) ->
                    _uiState.update { s ->
                        val updated = s.copy(focusMinutes = focus, breakMinutes = rest)
                        // A running countdown is never changed under the student's feet.
                        if (s.isRunning) updated else updated.copy(remainingMillis = updated.totalMillis)
                    }
                }
        }
    }

    fun selectMode(mode: TimerMode) {
        stopTicking()
        _uiState.update { s ->
            val next = s.copy(mode = mode, isRunning = false, lastCompletedMode = null)
            next.copy(remainingMillis = next.totalMillis)
        }
    }

    fun setDurationMinutes(minutes: Int) {
        if (_uiState.value.isRunning) return
        viewModelScope.launch {
            settingsRepository.update {
                if (_uiState.value.mode == TimerMode.FOCUS) it.copy(focusMinutes = minutes) else it.copy(breakMinutes = minutes)
            }
        }
    }

    fun start() {
        val s = _uiState.value
        if (s.isRunning) return
        val remaining = if (s.remainingMillis <= 0) s.totalMillis else s.remainingMillis
        deadline = clock.elapsedRealtimeMillis() + remaining
        _uiState.update { it.copy(isRunning = true, remainingMillis = remaining, lastCompletedMode = null) }
        tickJob = viewModelScope.launch {
            while (isActive) {
                val left = deadline - clock.elapsedRealtimeMillis()
                if (left <= 0) {
                    complete()
                    break
                }
                _uiState.update { it.copy(remainingMillis = left) }
                delay(tickMillis)
            }
        }
    }

    fun pause() {
        if (!_uiState.value.isRunning) return
        stopTicking()
        val left = (deadline - clock.elapsedRealtimeMillis()).coerceAtLeast(0)
        _uiState.update { it.copy(isRunning = false, remainingMillis = left) }
    }

    fun reset() {
        stopTicking()
        _uiState.update { it.copy(isRunning = false, remainingMillis = it.totalMillis, lastCompletedMode = null) }
    }

    private fun complete() {
        val finished = _uiState.value
        _uiState.update {
            it.copy(
                isRunning = false,
                remainingMillis = 0,
                lastCompletedMode = it.mode,
                completedFocusSessions = it.completedFocusSessions + if (it.mode == TimerMode.FOCUS) 1 else 0
            )
        }
        if (finished.mode == TimerMode.FOCUS) {
            viewModelScope.launch { studySessionRepository.recordFocusSession(finished.totalMillis / 1000) }
        }
    }

    private fun stopTicking() {
        tickJob?.cancel()
        tickJob = null
    }
}
