package au.edu.jcu.assessment.studyflow.ui.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import au.edu.jcu.assessment.studyflow.ui.components.EmptyState
import au.edu.jcu.assessment.studyflow.ui.components.LoadingState
import au.edu.jcu.assessment.studyflow.ui.components.ScreenColumn
import au.edu.jcu.assessment.studyflow.ui.components.ScreenHeader
import au.edu.jcu.assessment.studyflow.ui.components.StudyCard
import au.edu.jcu.assessment.studyflow.ui.components.formatClock
import au.edu.jcu.assessment.studyflow.ui.components.formatDate
import java.time.ZoneId

@Composable
fun HistoryScreen(viewModel: HistoryViewModel, onBack: () -> Unit, onOpenResult: (Long) -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    HistoryContent(state, onBack, onOpenResult)
}

@Composable
fun HistoryContent(state: HistoryUiState, onBack: () -> Unit, onOpenResult: (Long) -> Unit) {
    if (state.isLoading) {
        LoadingState("Loading your quiz history...")
        return
    }
    ScreenColumn {
        ScreenHeader("Quiz History", subtitle = "Tap a quiz to review it", onBack = onBack)
        if (state.sessions.isEmpty()) {
            EmptyState("No quizzes yet", "Completed quizzes are listed here, newest first.", icon = Icons.Filled.History)
        }
        state.sessions.forEach { quiz ->
            StudyCard(
                onClick = { onOpenResult(quiz.id) },
                modifier = Modifier.semantics(mergeDescendants = true) {
                    contentDescription = "${quiz.categoryName}, ${quiz.difficulty.label}, ${quiz.correctAnswers} of ${quiz.totalQuestions} correct, " +
                        formatDate(quiz.completedAt.atZone(ZoneId.systemDefault()).toLocalDate())
                }
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${quiz.categoryName} (${quiz.difficulty.label})", style = MaterialTheme.typography.titleSmall)
                        Text(
                            formatDate(quiz.completedAt.atZone(ZoneId.systemDefault()).toLocalDate()),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Column(horizontalAlignment = androidx.compose.ui.Alignment.End) {
                        Text("${quiz.correctAnswers}/${quiz.totalQuestions} (${quiz.accuracyPercent}%)", style = MaterialTheme.typography.titleSmall)
                        Text(formatClock(quiz.durationSeconds), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
