package au.edu.jcu.assessment.studyflow.ui.progress

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import au.edu.jcu.assessment.studyflow.domain.model.DailyActivity
import au.edu.jcu.assessment.studyflow.domain.model.SubjectAccuracy
import java.time.format.TextStyle
import java.util.Locale

/**
 * Plain-language description of the weekly chart. It is shown on screen AND used as the screen reader
 * description, so the information never depends on seeing the bars or their colour.
 */
fun weeklySummaryText(days: List<DailyActivity>): String {
    val total = days.sumOf { it.questionsAnswered }
    if (total == 0) return "No questions answered in the last 7 days."
    val best = days.maxBy { it.questionsAnswered }
    val bestDay = best.date.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
    val activeDays = days.count { it.questionsAnswered > 0 }
    return "$total questions answered over $activeDays active day${if (activeDays == 1) "" else "s"}. " +
        "Busiest day: $bestDay with ${best.questionsAnswered}."
}

/** Bar chart of questions answered per day. Every bar has its number printed above it. */
@Composable
fun WeeklyActivityChart(days: List<DailyActivity>, modifier: Modifier = Modifier) {
    val maxCount = (days.maxOfOrNull { it.questionsAnswered } ?: 0).coerceAtLeast(1)
    val chartHeight = 120.dp
    val summary = weeklySummaryText(days)
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                // One spoken description replaces announcing 7 separate bars.
                .clearAndSetSemantics { contentDescription = "Weekly activity chart. $summary" },
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            days.forEach { day ->
                Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("${day.questionsAnswered}", style = MaterialTheme.typography.labelMedium)
                    Box(modifier = Modifier.height(chartHeight), contentAlignment = Alignment.BottomCenter) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                // A day with 0 shows a thin baseline so the day is still visible.
                                .height((chartHeight * (day.questionsAnswered.toFloat() / maxCount)).coerceAtLeast(3.dp))
                                .background(
                                    if (day.questionsAnswered > 0) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outlineVariant,
                                    RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp)
                                )
                        )
                    }
                    Text(
                        day.date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.ENGLISH),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        Text(summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** One labelled bar per subject. The percentage is written out, not only drawn. */
@Composable
fun SubjectAccuracyBars(subjects: List<SubjectAccuracy>, modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        subjects.forEach { subject ->
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.semantics(mergeDescendants = true) {
                    contentDescription = "${subject.categoryName}: ${subject.accuracyPercent} percent correct, " +
                        "${subject.correct} of ${subject.answered} answers"
                }
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(subject.categoryName, style = MaterialTheme.typography.titleSmall)
                    Text("${subject.accuracyPercent}%  (${subject.correct}/${subject.answered})", style = MaterialTheme.typography.labelLarge)
                }
                LinearProgressIndicator(
                    progress = { subject.accuracyPercent / 100f },
                    modifier = Modifier.fillMaxWidth().height(10.dp).padding(0.dp),
                    trackColor = MaterialTheme.colorScheme.primaryContainer
                )
            }
        }
    }
}
