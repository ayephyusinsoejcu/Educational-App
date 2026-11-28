package au.edu.jcu.assessment.studyflow.ui.results

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import au.edu.jcu.assessment.studyflow.domain.model.Difficulty
import au.edu.jcu.assessment.studyflow.domain.model.QuizResultDetail
import au.edu.jcu.assessment.studyflow.ui.components.ErrorState
import au.edu.jcu.assessment.studyflow.ui.components.InfoBanner
import au.edu.jcu.assessment.studyflow.ui.components.KpiCard
import au.edu.jcu.assessment.studyflow.ui.components.LoadingState
import au.edu.jcu.assessment.studyflow.ui.components.ScreenColumn
import au.edu.jcu.assessment.studyflow.ui.components.ScreenHeader
import au.edu.jcu.assessment.studyflow.ui.components.SectionTitle
import au.edu.jcu.assessment.studyflow.ui.components.StudyCard
import au.edu.jcu.assessment.studyflow.ui.components.TestTags
import au.edu.jcu.assessment.studyflow.ui.components.formatClock
import au.edu.jcu.assessment.studyflow.ui.components.speakDuration
import au.edu.jcu.assessment.studyflow.ui.theme.StudyFlowTheme

@Composable
fun ResultsScreen(
    viewModel: ResultsViewModel,
    onRetry: (categoryId: Int, difficulty: Difficulty, questionCount: Int) -> Unit,
    onOpenRevision: () -> Unit,
    onDone: () -> Unit,
    onBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    ResultsContent(state, onRetry, onOpenRevision, onDone, onBack)
}

@Composable
fun ResultsContent(
    state: ResultsUiState,
    onRetry: (categoryId: Int, difficulty: Difficulty, questionCount: Int) -> Unit,
    onOpenRevision: () -> Unit,
    onDone: () -> Unit,
    onBack: () -> Unit
) {
    when (state) {
        ResultsUiState.Loading -> LoadingState("Loading your results...")
        ResultsUiState.NotFound -> ErrorState("These results could not be found. They may have been deleted.", secondaryLabel = "Back", onSecondary = onBack)
        is ResultsUiState.Loaded -> Loaded(state.detail, onRetry, onOpenRevision, onDone, onBack)
    }
}

@Composable
private fun Loaded(
    detail: QuizResultDetail,
    onRetry: (Int, Difficulty, Int) -> Unit,
    onOpenRevision: () -> Unit,
    onDone: () -> Unit,
    onBack: () -> Unit
) {
    val summary = detail.summary
    val mistakes = detail.mistakes
    ScreenColumn(modifier = Modifier.testTag(TestTags.RESULTS_SCREEN)) {
        ScreenHeader("Quiz results", subtitle = "${summary.categoryName} - ${summary.difficulty.label}", onBack = onBack)

        StudyCard(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.semantics(mergeDescendants = true) {
                contentDescription = "You scored ${summary.correctAnswers} out of ${summary.totalQuestions}, ${summary.accuracyPercent} percent"
            }
        ) {
            Text("Your score", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
            Text(
                "${summary.correctAnswers} / ${summary.totalQuestions}",
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Text(
                // Supportive for every score.
                when {
                    summary.accuracyPercent >= 80 -> "Great work! You know this topic well."
                    summary.accuracyPercent >= 50 -> "Good effort. Reviewing the mistakes below will help."
                    else -> "Every attempt helps you learn. Let's look at the questions below."
                },
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            KpiCard("Accuracy", "${summary.accuracyPercent}%", Modifier.weight(1f), spokenValue = "${summary.accuracyPercent} percent")
            KpiCard("Time", formatClock(summary.durationSeconds), Modifier.weight(1f), spokenValue = speakDuration(summary.durationSeconds))
        }

        if (mistakes.isEmpty()) {
            InfoBanner("No mistakes this time - nothing new to revise.")
        } else {
            InfoBanner(
                "${mistakes.size} question${if (mistakes.size == 1) " was" else "s were"} added to Smart Revision, " +
                    "so you can practise ${if (mistakes.size == 1) "it" else "them"} later."
            )
            SectionTitle("Review your mistakes")
            mistakes.forEach { item ->
                val fb = StudyFlowTheme.feedback
                StudyCard {
                    Text(item.question.text, style = MaterialTheme.typography.titleSmall)
                    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Cancel, contentDescription = null, tint = fb.onIncorrect)
                        Text("Your answer: ${item.selectedAnswer}", style = MaterialTheme.typography.bodyMedium)
                    }
                    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = fb.onCorrect)
                        Text("Correct answer: ${item.question.correctAnswer}", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }

        Button(
            onClick = { onRetry(summary.categoryId, summary.difficulty, summary.totalQuestions) },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Retry quiz") }
        if (mistakes.isNotEmpty()) {
            OutlinedButton(onClick = onOpenRevision, modifier = Modifier.fillMaxWidth()) { Text("Go to Smart Revision") }
        }
        OutlinedButton(onClick = onDone, modifier = Modifier.fillMaxWidth()) { Text("Back to Home") }
    }
}
