package au.edu.jcu.assessment.studyflow.ui.revision

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Style
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import au.edu.jcu.assessment.studyflow.domain.logic.RevisionScheduler
import au.edu.jcu.assessment.studyflow.ui.components.EmptyState
import au.edu.jcu.assessment.studyflow.ui.components.InfoBanner
import au.edu.jcu.assessment.studyflow.ui.components.KpiCard
import au.edu.jcu.assessment.studyflow.ui.components.LoadingState
import au.edu.jcu.assessment.studyflow.ui.components.ScreenColumn
import au.edu.jcu.assessment.studyflow.ui.components.ScreenHeader
import au.edu.jcu.assessment.studyflow.ui.components.TestTags

@Composable
fun RevisionScreen(viewModel: RevisionViewModel, onBack: () -> Unit, onStartQuiz: () -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    RevisionContent(state, viewModel::reveal, viewModel::review, onBack, onStartQuiz)
}

@Composable
fun RevisionContent(
    state: RevisionUiState,
    onReveal: () -> Unit,
    onReview: (knewIt: Boolean) -> Unit,
    onBack: () -> Unit,
    onStartQuiz: () -> Unit
) {
    if (state.isLoading) {
        LoadingState("Loading your flashcards...")
        return
    }
    ScreenColumn(modifier = Modifier.testTag(TestTags.REVISION_SCREEN)) {
        ScreenHeader("Smart Revision", subtitle = "Flashcards from questions you missed", onBack = onBack)

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            KpiCard("Due today", "${state.summary.dueToday}", Modifier.weight(1f))
            KpiCard("Mastered", "${state.summary.masteredCards}", Modifier.weight(1f), supporting = "of ${state.summary.totalCards} cards")
        }

        // Revision progress for today
        val done = state.summary.reviewedToday
        val total = state.summary.dueToday + done
        if (total > 0) {
            Text("Reviewed today: $done of $total", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            LinearProgressIndicator(
                progress = { state.summary.progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { contentDescription = "Revision progress: $done of $total cards reviewed today" },
                trackColor = MaterialTheme.colorScheme.primaryContainer
            )
        }

        when {
            state.hasNoCards -> EmptyState(
                title = "No flashcards yet",
                message = "When you answer a quiz question incorrectly, a flashcard is created here automatically.",
                icon = Icons.Filled.Style,
                actionLabel = "Start a quiz",
                onAction = onStartQuiz
            )
            state.allCaughtUp -> EmptyState(
                title = "You are all caught up",
                message = "No cards are due right now. Cards come back after 1, 3, 7 and 14 days, so check again later.",
                icon = Icons.Filled.CheckCircle
            )
            else -> state.currentCard?.let { card ->
                Flashcard(
                    question = card.question.text,
                    answer = card.question.correctAnswer,
                    isRevealed = state.isRevealed,
                    onReveal = onReveal
                )
                if (state.isRevealed) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(onClick = { onReview(false) }, modifier = Modifier.weight(1f).heightIn(min = 56.dp)) {
                            Icon(Icons.Filled.Replay, contentDescription = null, modifier = Modifier.padding(end = 8.dp))
                            Text("Review Again")
                        }
                        Button(onClick = { onReview(true) }, modifier = Modifier.weight(1f).heightIn(min = 56.dp)) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.padding(end = 8.dp))
                            Text("I Know This")
                        }
                    }
                    val steps = RevisionScheduler.INTERVALS
                    Text(
                        "Review Again brings this card back tomorrow. I Know This moves it along the ${steps.joinToString(", ")}-day schedule.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        InfoBanner("Flashcards are stored on this device, so you can revise without an internet connection.")
    }
}

@Composable
private fun Flashcard(question: String, answer: String, isRevealed: Boolean, onReveal: () -> Unit) {
    Surface(
        onClick = { if (!isRevealed) onReveal() },
        shape = RoundedCornerShape(24.dp),
        color = if (isRevealed) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        shadowElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 220.dp)
            .testTag(TestTags.FLASHCARD)
            .semantics(mergeDescendants = true) {
                contentDescription = if (isRevealed) "Flashcard. Question: $question. Answer: $answer"
                else "Flashcard. Question: $question. Double tap to reveal the answer."
            }
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(if (isRevealed) "Answer" else "Question", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            Text(
                if (isRevealed) answer else question,
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 12.dp)
            )
            if (isRevealed) {
                Text(question, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 16.dp))
            } else {
                Text("Tap the card to reveal the answer", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 16.dp))
            }
        }
    }
}
