package au.edu.jcu.assessment.studyflow.ui.settings

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import au.edu.jcu.assessment.studyflow.domain.model.DefaultDifficulty
import au.edu.jcu.assessment.studyflow.domain.model.ThemeMode
import au.edu.jcu.assessment.studyflow.domain.model.UserSettings
import au.edu.jcu.assessment.studyflow.ui.components.InfoBanner
import au.edu.jcu.assessment.studyflow.ui.components.ScreenColumn
import au.edu.jcu.assessment.studyflow.ui.components.ScreenHeader
import au.edu.jcu.assessment.studyflow.ui.components.SectionTitle
import au.edu.jcu.assessment.studyflow.ui.components.StudyCard
import au.edu.jcu.assessment.studyflow.ui.components.TestTags
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(viewModel: SettingsViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    SettingsContent(
        state = state,
        onTheme = viewModel::setThemeMode,
        onDefaultDifficulty = viewModel::setDefaultDifficulty,
        onQuestionCount = viewModel::setQuestionCount,
        onDailyGoal = viewModel::setDailyGoal,
        onShowTimer = viewModel::setShowQuizTimer,
        onFocusMinutes = viewModel::setFocusMinutes,
        onBreakMinutes = viewModel::setBreakMinutes,
        onDeleteHistory = viewModel::deleteLearningHistory,
        onDismissMessage = viewModel::dismissMessage
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsContent(
    state: SettingsUiState,
    onTheme: (ThemeMode) -> Unit,
    onDefaultDifficulty: (DefaultDifficulty) -> Unit,
    onQuestionCount: (Int) -> Unit,
    onDailyGoal: (Int) -> Unit,
    onShowTimer: (Boolean) -> Unit,
    onFocusMinutes: (Int) -> Unit,
    onBreakMinutes: (Int) -> Unit,
    onDeleteHistory: () -> Unit,
    onDismissMessage: () -> Unit
) {
    val s = state.settings
    var showDeleteDialog by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            icon = { Icon(Icons.Filled.DeleteForever, contentDescription = null) },
            title = { Text("Delete learning history?") },
            text = {
                Text(
                    "This permanently deletes your quiz results, answers, flashcards and focus-time records from this device. " +
                        "Your settings and saved practice questions are kept. This cannot be undone."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = { showDeleteDialog = false; onDeleteHistory() },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("confirm_delete")
                ) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { showDeleteDialog = false }) { Text("Cancel") } }
        )
    }

    ScreenColumn(modifier = Modifier.testTag(TestTags.SETTINGS_SCREEN)) {
        ScreenHeader("Settings", subtitle = "You are in control of StudyFlow")

        state.message?.let {
            InfoBanner(it)
            TextButton(onClick = onDismissMessage) { Text("Dismiss") }
        }

        // ---------------- Appearance ----------------
        SectionTitle("Appearance")
        StudyCard {
            Text("Theme", style = MaterialTheme.typography.titleSmall)
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                ThemeMode.entries.forEachIndexed { index, mode ->
                    SegmentedButton(
                        selected = s.themeMode == mode,
                        onClick = { onTheme(mode) },
                        shape = SegmentedButtonDefaults.itemShape(index, ThemeMode.entries.size),
                        modifier = Modifier.testTag("theme_${mode.name}")
                    ) { Text(mode.label) }
                }
            }
        }

        // ---------------- Learning ----------------
        SectionTitle("Learning")
        StudyCard {
            Text("Default difficulty", style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                DefaultDifficulty.entries.forEach { mode ->
                    FilterChip(
                        selected = s.defaultDifficulty == mode,
                        onClick = { onDefaultDifficulty(mode) },
                        label = { Text(mode.label) },
                        modifier = Modifier.testTag("difficulty_default_${mode.name}")
                    )
                }
            }
            Text(
                "\"Suggested\" follows StudyFlow's recommendation (based on your recent answers). You can always change the level before each quiz.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        StudyCard {
            LabelledSlider(
                label = "Questions per quiz",
                value = s.questionCount,
                range = UserSettings.QUESTION_COUNT_RANGE,
                step = 1,
                onChange = onQuestionCount,
                tag = "slider_questions"
            )
        }
        StudyCard {
            LabelledSlider(
                label = "Daily goal (questions)",
                value = s.dailyGoal,
                range = UserSettings.DAILY_GOAL_RANGE,
                step = 5,
                onChange = onDailyGoal,
                tag = "slider_goal"
            )
            Text("A goal is a guide, not a rule. There are no penalties for missing it.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        StudyCard {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .toggleable(value = s.showQuizTimer, role = Role.Switch, onValueChange = onShowTimer)
                    .testTag("toggle_timer"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Show quiz timer", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Hide it if a running clock makes you anxious. Your completion time is still recorded.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = s.showQuizTimer, onCheckedChange = null)
            }
        }

        // ---------------- Focus timer ----------------
        SectionTitle("Focus timer")
        StudyCard {
            Text("Focus length (minutes)", style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                UserSettings.FOCUS_OPTIONS.forEach { m ->
                    FilterChip(selected = s.focusMinutes == m, onClick = { onFocusMinutes(m) }, label = { Text("$m") })
                }
            }
            Text("Break length (minutes)", style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                UserSettings.BREAK_OPTIONS.forEach { m ->
                    FilterChip(selected = s.breakMinutes == m, onClick = { onBreakMinutes(m) }, label = { Text("$m") })
                }
            }
        }

        // ---------------- Privacy ----------------
        SectionTitle("Privacy and your data")
        StudyCard {
            Text("What StudyFlow stores", style = MaterialTheme.typography.titleSmall)
            Text(
                "On this device only: your quiz results and answers, flashcards, focus-timer time, saved practice questions, " +
                    "the academic calendar and these settings. This is used to show your progress and to suggest what to practise next.",
                style = MaterialTheme.typography.bodyMedium
            )
            Text("What goes over the internet", style = MaterialTheme.typography.titleSmall)
            Text(
                "Quiz questions are downloaded from opentdb.com (it receives the subject, level and number of questions you chose, " +
                    "and your IP address, as any website does). The daily message comes from dummyjson.com. " +
                    "Lofi music loads from jamendo.com only when you open the Lofi screen. " +
                    "Your results, answers and statistics are never uploaded anywhere.",
                style = MaterialTheme.typography.bodyMedium
            )
            Text("What StudyFlow does not do", style = MaterialTheme.typography.titleSmall)
            Text(
                "No account, no ads, no analytics or tracking. No access to your location, camera, microphone or contacts " +
                    "(the only permission is Internet). Data is excluded from Android cloud backup and device transfer. " +
                    "Uninstalling the app removes everything.",
                style = MaterialTheme.typography.bodyMedium
            )
        }
        Button(
            onClick = { showDeleteDialog = true },
            enabled = !state.isDeleting,
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error, contentColor = MaterialTheme.colorScheme.onError),
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("delete_history")
        ) { Text(if (state.isDeleting) "Deleting..." else "Delete learning history") }

        // ---------------- Accessibility ----------------
        SectionTitle("Accessibility")
        StudyCard {
            Text(
                "StudyFlow follows your system font size, works with TalkBack (all controls are labelled, charts have text summaries), " +
                    "never uses colour as the only signal, and uses touch targets of at least 48dp.",
                style = MaterialTheme.typography.bodyMedium
            )
            OutlinedButton(onClick = { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }) {
                Text("Open Android accessibility settings")
            }
        }

        // ---------------- Fairness / ethics ----------------
        SectionTitle("How StudyFlow suggests difficulty")
        StudyCard {
            Text(
                "Suggestions follow three simple rules based on your recent answers: below 50% correct suggests Easy, 50% to just under 80% " +
                    "suggests Medium, and 80% or more suggests Hard. It needs at least 10 answers first. No AI service is used and the rules " +
                    "never judge ability - they only help you pick a useful level. You can override every suggestion.",
                style = MaterialTheme.typography.bodyMedium
            )
        }

        // ---------------- About ----------------
        SectionTitle("About and credits")
        StudyCard {
            Text(
                "Quiz questions: Open Trivia DB (opentdb.com), licensed CC BY-SA 4.0. " +
                    "Lofi music: Jamendo catalogue, Creative Commons tracks with the artist and licence shown in the player. " +
                    "Daily messages: dummyjson.com.",
                style = MaterialTheme.typography.bodyMedium
            )
            Text("StudyFlow 1.0 - CP3406 Assessment 3", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Slider with a visible value and a spoken description (label + current value). */
@Composable
private fun LabelledSlider(label: String, value: Int, range: IntRange, step: Int, onChange: (Int) -> Unit, tag: String) {
    val steps = ((range.last - range.first) / step) - 1
    Text("$label: $value", style = MaterialTheme.typography.titleSmall)
    Slider(
        value = value.toFloat(),
        onValueChange = { raw ->
            val snapped = (raw / step).roundToInt() * step
            onChange(snapped.coerceIn(range))
        },
        valueRange = range.first.toFloat()..range.last.toFloat(),
        steps = steps.coerceAtLeast(0),
        modifier = Modifier
            .testTag(tag)
            .semantics { contentDescription = label; stateDescription = "$value" }
    )
}
