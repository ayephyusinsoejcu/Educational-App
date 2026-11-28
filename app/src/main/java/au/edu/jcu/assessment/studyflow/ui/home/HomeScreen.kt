package au.edu.jcu.assessment.studyflow.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import au.edu.jcu.assessment.studyflow.ui.components.InfoBanner
import au.edu.jcu.assessment.studyflow.ui.components.LoadingState
import au.edu.jcu.assessment.studyflow.ui.components.ScreenColumn
import au.edu.jcu.assessment.studyflow.ui.components.SectionTitle
import au.edu.jcu.assessment.studyflow.ui.components.StudyCard
import au.edu.jcu.assessment.studyflow.ui.components.TestTags
import au.edu.jcu.assessment.studyflow.ui.components.formatDateRange

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onStartQuiz: () -> Unit,
    onOpenRevision: () -> Unit,
    onOpenTimer: () -> Unit,
    onOpenCalendar: () -> Unit,
    onOpenLofi: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    HomeContent(state, viewModel::refreshMotivation, onStartQuiz, onOpenRevision, onOpenTimer, onOpenCalendar, onOpenLofi)
}

@Composable
fun HomeContent(
    state: HomeUiState,
    onRefreshMotivation: () -> Unit,
    onStartQuiz: () -> Unit,
    onOpenRevision: () -> Unit,
    onOpenTimer: () -> Unit,
    onOpenCalendar: () -> Unit,
    onOpenLofi: () -> Unit
) {
    if (state.isLoading) {
        LoadingState("Loading your dashboard...")
        return
    }
    ScreenColumn(modifier = Modifier.testTag(TestTags.HOME_SCREEN)) {
        // 1. Welcome message
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            val greeting = when (state.timeOfDay) {
                TimeOfDay.MORNING -> "Good morning"
                TimeOfDay.AFTERNOON -> "Good afternoon"
                TimeOfDay.EVENING -> "Good evening"
            }
            Text(greeting, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground)
            Text("Welcome to StudyFlow. Let's learn at your pace.", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        DailyGoalCard(state)
        RecommendationCard(state, onStartQuiz)

        // Quick actions: Start Quiz, Smart Revision, Focus Timer, Academic Calendar (+ Lofi)
        SectionTitle("Quick actions")
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            QuickActionTile(Icons.Filled.PlayArrow, "Start Quiz", null, onStartQuiz, Modifier.weight(1f).testTag(TestTags.START_QUIZ))
            QuickActionTile(
                Icons.Filled.Style, "Smart Revision",
                if (state.dueFlashcards == 1) "1 card due" else "${state.dueFlashcards} cards due",
                onOpenRevision, Modifier.weight(1f)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            QuickActionTile(Icons.Filled.Timer, "Focus Timer", null, onOpenTimer, Modifier.weight(1f))
            QuickActionTile(Icons.Filled.CalendarMonth, "Academic Calendar", null, onOpenCalendar, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            QuickActionTile(Icons.Filled.MusicNote, "Lofi Music", "Optional study music", onOpenLofi, Modifier.weight(1f))
            Column(modifier = Modifier.weight(1f)) {}
        }

        ExamCard(state.nextExam)
        MotivationCard(state.motivation, onRefreshMotivation)
    }
}

@Composable
private fun DailyGoalCard(state: HomeUiState) {
    StudyCard {
        Text("Daily goal", style = MaterialTheme.typography.titleMedium)
        Text(
            "${state.answeredToday} of ${state.dailyGoal} questions",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.primary
        )
        LinearProgressIndicator(
            progress = { state.goalProgress },
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .semantics { contentDescription = "Daily goal progress: ${state.answeredToday} of ${state.dailyGoal} questions" },
            trackColor = MaterialTheme.colorScheme.primaryContainer,
            strokeCap = androidx.compose.ui.graphics.StrokeCap.Round
        )
        Text(
            // Supportive wording only: no guilt, no streak pressure.
            text = if (state.goalReached) "You reached today's goal. Well done!"
            else "${state.remainingToGoal} more to reach today's goal - at your own pace.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun RecommendationCard(state: HomeUiState, onStart: () -> Unit) {
    val rec = state.recommendation ?: return
    val advice = rec.adviceFor(rec.suggestedSubject)
    StudyCard(containerColor = MaterialTheme.colorScheme.primaryContainer) {
        Text("Suggested for you", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
        Text(
            "${rec.suggestedSubject.name} - ${advice.difficulty.label}",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onPrimaryContainer
        )
        // Transparency: always show WHY.
        Text(rec.subjectExplanation, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
        Text(advice.explanation, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
        Button(onClick = onStart, modifier = Modifier.padding(top = 4.dp)) { Text("Choose a quiz") }
    }
}

@Composable
private fun QuickActionTile(
    icon: ImageVector,
    label: String,
    supporting: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    StudyCard(modifier = modifier, onClick = onClick) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
        Text(label, style = MaterialTheme.typography.titleSmall)
        if (supporting != null) {
            Text(supporting, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ExamCard(exam: ExamInfo?) {
    StudyCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Filled.Event, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text("Upcoming examination", style = MaterialTheme.typography.titleMedium)
        }
        if (exam == null) {
            Text(
                "No upcoming exam periods in your calendar.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            Text("${exam.title} (${exam.trimesterCode})", style = MaterialTheme.typography.titleMedium)
            Text(formatDateRange(exam.startDate, exam.endDate), style = MaterialTheme.typography.bodyMedium)
            val countdown = when {
                exam.isOngoing -> "Happening now"
                exam.daysUntilStart == 0L -> "Starts today"
                exam.daysUntilStart == 1L -> "Starts tomorrow"
                else -> "Starts in ${exam.daysUntilStart} days"
            }
            Text(countdown, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun MotivationCard(motivation: MotivationUiState, onRefresh: () -> Unit) {
    StudyCard(containerColor = MaterialTheme.colorScheme.surfaceVariant) {
        Text("Daily message", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        when {
            motivation.isLoading -> Text("Loading...", style = MaterialTheme.typography.bodyMedium)
            else -> {
                Text(motivation.text.orEmpty(), style = MaterialTheme.typography.bodyLarge)
                motivation.author?.let {
                    Text("- $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (!motivation.isOnline) {
                    InfoBanner("Showing a built-in message (offline or the quote service is unavailable).")
                }
                TextButton(onClick = onRefresh) { Text("Show another message") }
            }
        }
    }
}
