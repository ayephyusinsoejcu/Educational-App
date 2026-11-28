package au.edu.jcu.assessment.studyflow.ui.quiz

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.SdStorage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import au.edu.jcu.assessment.studyflow.domain.model.QuestionSource
import au.edu.jcu.assessment.studyflow.ui.components.ErrorState
import au.edu.jcu.assessment.studyflow.ui.components.InfoBanner
import au.edu.jcu.assessment.studyflow.ui.components.LoadingState
import au.edu.jcu.assessment.studyflow.ui.components.ScreenColumn
import au.edu.jcu.assessment.studyflow.ui.components.StudyCard
import au.edu.jcu.assessment.studyflow.ui.components.TestTags
import au.edu.jcu.assessment.studyflow.ui.components.formatClock
import au.edu.jcu.assessment.studyflow.ui.components.speakDuration
import au.edu.jcu.assessment.studyflow.ui.theme.StudyFlowTheme

@Composable
fun QuizScreen(
    viewModel: QuizViewModel,
    onExit: () -> Unit,
    onFinished: (sessionId: Long) -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    // When the results are safely saved, move on to the results screen.
    LaunchedEffect(state.savedSessionId) {
        state.savedSessionId?.let(onFinished)
    }

    QuizContent(
        state = state,
        onSelectAnswer = viewModel::selectAnswer,
        onNext = viewModel::next,
        onRetryLoad = viewModel::retryLoad,
        onRetrySave = viewModel::retrySave,
        onExit = onExit
    )
}

@Composable
fun QuizContent(
    state: QuizUiState,
    onSelectAnswer: (String) -> Unit,
    onNext: () -> Unit,
    onRetryLoad: () -> Unit,
    onRetrySave: () -> Unit,
    onExit: () -> Unit
) {
    var showExitDialog by rememberSaveable { mutableStateOf(false) }

    // Confirmation before abandoning an active quiz: covers the system Back button/gesture AND the close icon.
    BackHandler(enabled = state.needsExitConfirmation) { showExitDialog = true }

    if (showExitDialog) {
        AlertDialog(
            onDismissRequest = { showExitDialog = false },
            title = { Text("Leave this quiz?") },
            text = { Text("Your answers in this quiz have not been saved and will be lost.") },
            confirmButton = {
                TextButton(onClick = { showExitDialog = false; onExit() }) { Text("Leave quiz") }
            },
            dismissButton = {
                TextButton(onClick = { showExitDialog = false }) { Text("Keep going") }
            }
        )
    }

    Column(modifier = Modifier.testTag(TestTags.QUIZ_SCREEN)) {
        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { if (state.needsExitConfirmation) showExitDialog = true else onExit() }) {
                Icon(Icons.Filled.Close, contentDescription = "Exit quiz")
            }
            Text("Quiz", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            if (state.phase == QuizPhase.ACTIVE && state.showTimer) {
                Text(
                    "Time ${formatClock(state.elapsedSeconds)}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(end = 12.dp).semantics { contentDescription = "Time elapsed: ${speakDuration(state.elapsedSeconds)}" }
                )
            }
        }

        when (state.phase) {
            QuizPhase.LOADING -> LoadingState("Preparing your questions...")
            QuizPhase.ERROR -> ErrorState(
                message = state.message.orEmpty(),
                onRetry = onRetryLoad,
                secondaryLabel = "Back",
                onSecondary = onExit
            )
            QuizPhase.ACTIVE -> ActiveQuiz(state, onSelectAnswer, onNext)
            QuizPhase.SAVING, QuizPhase.FINISHED -> LoadingState("Saving your results...")
            QuizPhase.SAVE_ERROR -> ErrorState(
                message = state.message.orEmpty(),
                onRetry = onRetrySave,
                secondaryLabel = "Leave without saving",
                onSecondary = { showExitDialog = true }
            )
        }
    }
}

@Composable
private fun ActiveQuiz(state: QuizUiState, onSelectAnswer: (String) -> Unit, onNext: () -> Unit) {
    val question = state.question ?: return
    ScreenColumn {
        // Where the questions came from (online vs saved on this device).
        SourceBadge(state.source)
        state.notice?.let { InfoBanner(it) }

        // Progress indicator
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                "Question ${state.currentIndex + 1} of ${state.totalQuestions}",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            LinearProgressIndicator(
                progress = { (state.currentIndex + 1).toFloat() / state.totalQuestions },
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { contentDescription = "Question ${state.currentIndex + 1} of ${state.totalQuestions}" },
                trackColor = MaterialTheme.colorScheme.primaryContainer
            )
        }

        StudyCard(containerColor = MaterialTheme.colorScheme.surface) {
            Text(
                question.text,
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.testTag(TestTags.QUESTION_TEXT)
            )
        }

        state.options.forEach { option ->
            AnswerOption(
                text = option,
                isSelected = option == state.selectedAnswer,
                isCorrectAnswer = option == question.correctAnswer,
                isLocked = state.isAnswerLocked,
                onClick = { onSelectAnswer(option) }
            )
        }

        if (state.isAnswerLocked) {
            FeedbackCard(isCorrect = state.isSelectionCorrect == true, correctAnswer = question.correctAnswer)
            Button(
                onClick = onNext,
                modifier = Modifier.fillMaxWidth().testTag(TestTags.NEXT_BUTTON)
            ) { Text(if (state.isLastQuestion) "See results" else "Next question") }
        }
    }
}

@Composable
private fun SourceBadge(source: QuestionSource?) {
    val online = source == QuestionSource.ONLINE
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(
            if (online) Icons.Filled.CloudDone else Icons.Filled.SdStorage,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp)
        )
        Text(
            if (online) "Online questions (Open Trivia DB)" else "Saved questions from this device",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary
        )
    }
}

/**
 * Colour is never the only signal: after answering, the correct option shows a check icon and the text
 * "Correct answer", and a wrong pick shows a cross icon and "Your answer".
 */
@Composable
private fun AnswerOption(
    text: String,
    isSelected: Boolean,
    isCorrectAnswer: Boolean,
    isLocked: Boolean,
    onClick: () -> Unit
) {
    val feedback = StudyFlowTheme.feedback
    val (container, content, border) = when {
        isLocked && isCorrectAnswer -> Triple(feedback.correctContainer, feedback.onCorrect, feedback.onCorrect)
        isLocked && isSelected -> Triple(feedback.incorrectContainer, feedback.onIncorrect, feedback.onIncorrect)
        else -> Triple(MaterialTheme.colorScheme.surface, MaterialTheme.colorScheme.onSurface, MaterialTheme.colorScheme.outline)
    }
    val status = when {
        isLocked && isCorrectAnswer -> "Correct answer"
        isLocked && isSelected -> "Your answer, incorrect"
        else -> null
    }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = container,
        contentColor = content,
        border = BorderStroke(if (status != null) 2.dp else 1.dp, border),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .testTag(TestTags.answerOption(text))
            .semantics {
                role = Role.Button
                if (status != null) stateDescription = status
            }
    ) {
        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            if (status != null) {
                Icon(if (isCorrectAnswer) Icons.Filled.CheckCircle else Icons.Filled.Cancel, contentDescription = null)
                Text(if (isCorrectAnswer) "Correct answer" else "Your answer", style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
private fun FeedbackCard(isCorrect: Boolean, correctAnswer: String) {
    val feedback = StudyFlowTheme.feedback
    StudyCard(
        modifier = Modifier
            .testTag(TestTags.FEEDBACK)
            .semantics { liveRegion = LiveRegionMode.Polite },
        containerColor = if (isCorrect) feedback.correctContainer else feedback.incorrectContainer
    ) {
        val color = if (isCorrect) feedback.onCorrect else feedback.onIncorrect
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(if (isCorrect) Icons.Filled.CheckCircle else Icons.Filled.Cancel, contentDescription = null, tint = color)
            Text(
                if (isCorrect) "Correct! Well done." else "Not quite - mistakes help us learn.",
                style = MaterialTheme.typography.titleMedium,
                color = color
            )
        }
        if (!isCorrect) {
            Text("The correct answer is: $correctAnswer", style = MaterialTheme.typography.bodyMedium, color = color)
            Text("This question will be added to Smart Revision.", style = MaterialTheme.typography.bodySmall, color = color)
        }
    }
}
