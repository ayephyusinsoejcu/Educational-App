package au.edu.jcu.assessment.studyflow.ui.progress

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import au.edu.jcu.assessment.studyflow.domain.model.LearningStatistics
import au.edu.jcu.assessment.studyflow.domain.model.StatsPeriod
import au.edu.jcu.assessment.studyflow.ui.components.EmptyState
import au.edu.jcu.assessment.studyflow.ui.components.KpiCard
import au.edu.jcu.assessment.studyflow.ui.components.LoadingState
import au.edu.jcu.assessment.studyflow.ui.components.ScreenColumn
import au.edu.jcu.assessment.studyflow.ui.components.ScreenHeader
import au.edu.jcu.assessment.studyflow.ui.components.SectionTitle
import au.edu.jcu.assessment.studyflow.ui.components.StudyCard
import au.edu.jcu.assessment.studyflow.ui.components.TestTags
import au.edu.jcu.assessment.studyflow.ui.components.formatClock
import au.edu.jcu.assessment.studyflow.ui.components.formatDate
import au.edu.jcu.assessment.studyflow.ui.components.formatStudyTime
import java.time.ZoneId

@Composable
fun ProgressScreen(viewModel: StatisticsViewModel, onOpenHistory: () -> Unit, onStartLearning: () -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    ProgressContent(state, viewModel::selectPeriod, onOpenHistory, onStartLearning)
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ProgressContent(
    state: StatisticsUiState,
    onSelectPeriod: (StatsPeriod) -> Unit,
    onOpenHistory: () -> Unit,
    onStartLearning: () -> Unit
) {
    ScreenColumn(modifier = Modifier.testTag(TestTags.PROGRESS_SCREEN)) {
        ScreenHeader("Progress", subtitle = "Your learning, calculated from your saved results")

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatsPeriod.entries.forEach { period ->
                FilterChip(
                    selected = state.period == period,
                    onClick = { onSelectPeriod(period) },
                    label = { Text(period.label) },
                    modifier = Modifier.testTag("period_${period.name}")
                )
            }
        }

        val stats = state.statistics
        if (state.isLoading || stats == null) {
            LoadingState("Calculating your statistics...")
            return@ScreenColumn
        }
        if (!stats.hasData) {
            EmptyState(
                title = "No learning history yet",
                message = if (state.period == StatsPeriod.ALL) "Complete a quiz and your progress will appear here."
                else "Nothing recorded in this period. Try All time, or complete a quiz.",
                icon = Icons.Filled.BarChart,
                actionLabel = "Start learning",
                onAction = onStartLearning
            )
            return@ScreenColumn
        }

        // ---- KPI cards (wrap to 2, 3 or 4 per row depending on screen width) ----
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            maxItemsInEachRow = 4,
            modifier = Modifier.fillMaxWidth()
        ) {
            val kpi = Modifier.weight(1f).widthIn(min = 140.dp)
            KpiCard("Quizzes completed", "${stats.completedQuizzes}", kpi)
            KpiCard("Questions answered", "${stats.totalAnswered}", kpi)
            KpiCard("Correct", "${stats.correctAnswers}", kpi)
            KpiCard("Incorrect", "${stats.incorrectAnswers}", kpi)
            KpiCard(
                "Overall accuracy",
                stats.accuracyPercent?.let { "$it%" } ?: "-",
                kpi,
                spokenValue = stats.accuracyPercent?.let { "$it percent" } ?: "no data yet",
                supporting = "${stats.correctAnswers} of ${stats.totalAnswered} correct"
            )
            KpiCard(
                "Average quiz score",
                stats.averageScorePercent?.let { "$it%" } ?: "-",
                kpi,
                spokenValue = stats.averageScorePercent?.let { "$it percent" } ?: "no data yet"
            )
            KpiCard("Study time", formatStudyTime(stats.studySeconds), kpi, supporting = "Completed focus sessions")
            KpiCard("Flashcards reviewed", "${stats.flashcardsReviewed}", kpi, supporting = "${stats.flashcardsMastered} mastered")
        }

        // ---- Weekly activity ----
        SectionTitle("Weekly activity")
        StudyCard { WeeklyActivityChart(stats.weeklyActivity) }

        // ---- Subjects ----
        SectionTitle("Subject performance")
        if (stats.subjects.isEmpty()) {
            Text("Answer questions in a subject to see how you are doing.", style = MaterialTheme.typography.bodyMedium)
        } else {
            StudyCard { SubjectAccuracyBars(stats.subjects) }
            StrongestWeakest(stats)
        }

        // ---- Recent quizzes ----
        SectionTitle("Recent quizzes")
        if (stats.recentQuizzes.isEmpty()) {
            Text("No quizzes in this period.", style = MaterialTheme.typography.bodyMedium)
        } else {
            StudyCard {
                stats.recentQuizzes.forEach { quiz ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${quiz.categoryName} (${quiz.difficulty.label})", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        Text("${quiz.correctAnswers}/${quiz.totalQuestions} - ${formatClock(quiz.durationSeconds)}", style = MaterialTheme.typography.labelLarge)
                    }
                    Text(
                        formatDate(quiz.completedAt.atZone(ZoneId.systemDefault()).toLocalDate()),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        OutlinedButton(onClick = onOpenHistory, modifier = Modifier.fillMaxWidth()) { Text("View full quiz history") }
    }
}

@Composable
private fun StrongestWeakest(stats: LearningStatistics) {
    val strongest = stats.strongestSubject
    val weakest = stats.weakestSubject
    if (strongest == null || weakest == null) {
        Text(
            "Strongest and weakest subjects appear once you have practised two subjects with different results.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        return
    }
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
        KpiCard("Strongest subject", strongest.categoryName, Modifier.weight(1f), supporting = "${strongest.accuracyPercent}% correct")
        KpiCard("Needs more practice", weakest.categoryName, Modifier.weight(1f), supporting = "${weakest.accuracyPercent}% correct")
    }
}
