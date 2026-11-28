package au.edu.jcu.assessment.studyflow.ui.timer

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import au.edu.jcu.assessment.studyflow.domain.model.UserSettings
import au.edu.jcu.assessment.studyflow.ui.components.InfoBanner
import au.edu.jcu.assessment.studyflow.ui.components.ScreenColumn
import au.edu.jcu.assessment.studyflow.ui.components.ScreenHeader
import au.edu.jcu.assessment.studyflow.ui.components.StudyCard
import au.edu.jcu.assessment.studyflow.ui.components.formatClock
import au.edu.jcu.assessment.studyflow.ui.components.speakDuration

@Composable
fun TimerScreen(viewModel: TimerViewModel, onBack: () -> Unit, onOpenLofi: () -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    TimerContent(
        state = state,
        onMode = viewModel::selectMode,
        onDuration = viewModel::setDurationMinutes,
        onStart = viewModel::start,
        onPause = viewModel::pause,
        onReset = viewModel::reset,
        onBack = onBack,
        onOpenLofi = onOpenLofi
    )
}

@Composable
fun TimerContent(
    state: TimerUiState,
    onMode: (TimerMode) -> Unit,
    onDuration: (Int) -> Unit,
    onStart: () -> Unit,
    onPause: () -> Unit,
    onReset: () -> Unit,
    onBack: () -> Unit,
    onOpenLofi: () -> Unit
) {
    ScreenColumn {
        ScreenHeader("Focus Timer", subtitle = "Study in focused blocks with short breaks", onBack = onBack)

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TimerMode.entries.forEach { mode ->
                FilterChip(
                    selected = state.mode == mode,
                    onClick = { onMode(mode) },
                    label = { Text(mode.label) },
                    modifier = Modifier.testTag("timer_mode_${mode.name}")
                )
            }
        }

        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(
                progress = { state.progress },
                modifier = Modifier.size(240.dp),
                strokeWidth = 12.dp,
                trackColor = MaterialTheme.colorScheme.primaryContainer,
                strokeCap = StrokeCap.Round
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    formatClock(state.remainingSeconds),
                    style = MaterialTheme.typography.displayMedium,
                    modifier = Modifier.semantics { contentDescription = "Time remaining: ${speakDuration(state.remainingSeconds)}" }
                )
                Text(state.mode.label, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            if (state.isRunning) {
                Button(onClick = onPause, modifier = Modifier.weight(1f).heightIn(min = 56.dp)) {
                    Icon(Icons.Filled.Pause, contentDescription = null, modifier = Modifier.padding(end = 8.dp))
                    Text("Pause")
                }
            } else {
                Button(onClick = onStart, modifier = Modifier.weight(1f).heightIn(min = 56.dp)) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.padding(end = 8.dp))
                    Text("Start")
                }
            }
            OutlinedButton(onClick = onReset, modifier = Modifier.weight(1f).heightIn(min = 56.dp)) {
                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.padding(end = 8.dp))
                Text("Reset")
            }
        }

        state.lastCompletedMode?.let { done ->
            InfoBanner(
                if (done == TimerMode.FOCUS) "Focus session complete and saved to your progress. A short break helps you remember more."
                else "Break finished. Ready for another focus block when you are."
            )
        }

        StudyCard {
            Text("${state.mode.label} length (minutes)", style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val options = if (state.mode == TimerMode.FOCUS) UserSettings.FOCUS_OPTIONS else UserSettings.BREAK_OPTIONS
                val selected = if (state.mode == TimerMode.FOCUS) state.focusMinutes else state.breakMinutes
                options.forEach { m ->
                    FilterChip(selected = selected == m, onClick = { onDuration(m) }, enabled = !state.isRunning, label = { Text("$m") })
                }
            }
            Text(
                "Focus sessions completed this time: ${state.completedFocusSessions}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        StudyCard(onClick = onOpenLofi) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(Icons.Filled.MusicNote, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column {
                    Text("Lofi study music", style = MaterialTheme.typography.titleSmall)
                    Text("Optional. Starts only when you press play.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
