package au.edu.jcu.assessment.studyflow.ui.learn

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Style
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import au.edu.jcu.assessment.studyflow.domain.model.Difficulty
import au.edu.jcu.assessment.studyflow.domain.model.QuizLimits
import au.edu.jcu.assessment.studyflow.domain.model.Subject
import au.edu.jcu.assessment.studyflow.domain.model.UserSettings
import au.edu.jcu.assessment.studyflow.ui.components.InfoBanner
import au.edu.jcu.assessment.studyflow.ui.components.LoadingState
import au.edu.jcu.assessment.studyflow.ui.components.ScreenColumn
import au.edu.jcu.assessment.studyflow.ui.components.ScreenHeader
import au.edu.jcu.assessment.studyflow.ui.components.SectionTitle
import au.edu.jcu.assessment.studyflow.ui.components.StudyCard
import au.edu.jcu.assessment.studyflow.ui.components.TestTags
import kotlin.math.roundToInt

@Composable
fun LearnScreen(
    viewModel: LearnViewModel,
    onStartQuiz: (subjectId: Int, difficulty: Difficulty, questionCount: Int, savedOnly: Boolean) -> Unit,
    onOpenRevision: () -> Unit,
    onOpenHistory: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LearnContent(
        state = state,
        onSelectSubject = viewModel::selectSubject,
        onSelectDifficulty = viewModel::selectDifficulty,
        onUseSuggested = viewModel::useSuggestedDifficulty,
        onQuestionCount = viewModel::setQuestionCount,
        onPractiseSaved = viewModel::setPractiseSavedOnly,
        onStartQuiz = { onStartQuiz(state.selectedSubject.id, state.difficulty, state.questionCount, state.practiseSavedOnly) },
        onOpenRevision = onOpenRevision,
        onOpenHistory = onOpenHistory
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LearnContent(
    state: LearnUiState,
    onSelectSubject: (Subject) -> Unit,
    onSelectDifficulty: (Difficulty) -> Unit,
    onUseSuggested: () -> Unit,
    onQuestionCount: (Int) -> Unit,
    onPractiseSaved: (Boolean) -> Unit,
    onStartQuiz: () -> Unit,
    onOpenRevision: () -> Unit,
    onOpenHistory: () -> Unit
) {
    if (state.isLoading) {
        LoadingState("Preparing your suggestions...")
        return
    }
    val notEnoughSaved = state.practiseSavedOnly && state.savedQuestionCount < QuizLimits.MIN_PLAYABLE_QUESTIONS

    ScreenColumn(modifier = Modifier.testTag(TestTags.LEARN_SCREEN)) {
        ScreenHeader("Learn", subtitle = "Choose a subject and level, then start a quiz.")

        // ---- Subject ----
        SectionTitle("Subject")
        state.subjects.forEach { subject ->
            ChoiceCard(
                title = subject.name,
                subtitle = subject.description,
                badge = if (subject.id == state.suggestedSubject?.id) "Suggested" else null,
                selected = subject.id == state.selectedSubject.id,
                onClick = { onSelectSubject(subject) },
                modifier = Modifier.testTag(TestTags.subject(subject.id))
            )
        }
        if (state.needsExtraRevision) {
            InfoBanner(state.subjectExplanation)
        }

        // ---- Difficulty ----
        SectionTitle("Difficulty")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Difficulty.entries.forEach { level ->
                FilterChip(
                    selected = level == state.difficulty,
                    onClick = { onSelectDifficulty(level) },
                    label = { Text(level.label) },
                    modifier = Modifier.testTag(TestTags.difficulty(level.label))
                )
            }
        }
        StudyCard(containerColor = MaterialTheme.colorScheme.surfaceVariant) {
            Text("Suggested level: ${state.recommendedDifficulty.label}", style = MaterialTheme.typography.titleSmall)
            Text(state.difficultyExplanation, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (state.differsFromSuggestion) {
                Text(
                    "You chose ${state.difficulty.label}. That is completely fine - you decide.",
                    style = MaterialTheme.typography.bodyMedium
                )
                TextButton(onClick = onUseSuggested) { Text("Use suggested level") }
            }
        }

        // ---- Number of questions ----
        SectionTitle("Number of questions: ${state.questionCount}")
        Slider(
            value = state.questionCount.toFloat(),
            onValueChange = { onQuestionCount(it.roundToInt()) },
            valueRange = UserSettings.QUESTION_COUNT_RANGE.first.toFloat()..UserSettings.QUESTION_COUNT_RANGE.last.toFloat(),
            steps = UserSettings.QUESTION_COUNT_RANGE.last - UserSettings.QUESTION_COUNT_RANGE.first - 1,
            modifier = Modifier.semantics { contentDescription = "Number of questions"; stateDescription = "${state.questionCount} questions" }
        )

        // ---- Online / offline ----
        StudyCard {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier
                .fillMaxWidth()
                .toggleable(value = state.practiseSavedOnly, role = Role.Switch, onValueChange = onPractiseSaved)) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Practise saved questions (offline)", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "${state.savedQuestionCount} saved question${if (state.savedQuestionCount == 1) "" else "s"} for this subject and level.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = state.practiseSavedOnly, onCheckedChange = null)
            }
            Text(
                if (state.practiseSavedOnly) "Questions will come from this device. No internet needed."
                else "Questions are downloaded from Open Trivia DB. If you are offline, saved questions are used automatically.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Button(
            onClick = onStartQuiz,
            enabled = !notEnoughSaved,
            modifier = Modifier.fillMaxWidth().testTag(TestTags.START_QUIZ)
        ) { Text("Start quiz") }
        if (notEnoughSaved) {
            Text(
                "At least ${QuizLimits.MIN_PLAYABLE_QUESTIONS} saved questions are needed. Play one online quiz in this subject and level first.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // ---- Shortcuts ----
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(onClick = onOpenRevision, modifier = Modifier.weight(1f)) {
                Icon(Icons.Filled.Style, contentDescription = null, modifier = Modifier.padding(end = 8.dp))
                Text("Smart Revision")
            }
            OutlinedButton(onClick = onOpenHistory, modifier = Modifier.weight(1f)) {
                Icon(Icons.Filled.History, contentDescription = null, modifier = Modifier.padding(end = 8.dp))
                Text("Quiz History")
            }
        }
    }
}

/** A large, selectable card that behaves as ONE radio button for screen readers. */
@Composable
private fun ChoiceCard(
    title: String,
    subtitle: String,
    badge: String?,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val borderColor = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(if (selected) 2.dp else 1.dp, borderColor),
        modifier = modifier
            .fillMaxWidth()
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
    ) {
        Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            RadioButton(selected = selected, onClick = null, modifier = Modifier.padding(8.dp))
            Column(modifier = Modifier.weight(1f).padding(vertical = 8.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (badge != null) {
                Text(badge, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(end = 12.dp))
            }
        }
    }
}
