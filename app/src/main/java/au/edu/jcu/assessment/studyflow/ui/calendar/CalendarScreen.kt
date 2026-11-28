package au.edu.jcu.assessment.studyflow.ui.calendar

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import au.edu.jcu.assessment.studyflow.domain.model.CalendarEvent
import au.edu.jcu.assessment.studyflow.domain.model.CalendarEventType
import au.edu.jcu.assessment.studyflow.ui.components.LoadingState
import au.edu.jcu.assessment.studyflow.ui.components.ScreenColumn
import au.edu.jcu.assessment.studyflow.ui.components.ScreenHeader
import au.edu.jcu.assessment.studyflow.ui.components.SectionTitle
import au.edu.jcu.assessment.studyflow.ui.components.StudyCard
import au.edu.jcu.assessment.studyflow.ui.components.formatDateRange
import au.edu.jcu.assessment.studyflow.ui.theme.StudyFlowTheme

private const val OFFICIAL_CALENDAR_URL = "https://www.jcu.edu.sg/courses-and-study/admissions/academic-calendar"

@Composable
fun CalendarScreen(viewModel: CalendarViewModel, onBack: () -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    CalendarContent(state, viewModel::selectTrimester, onBack)
}

@Composable
fun CalendarContent(state: CalendarUiState, onSelectTrimester: (String) -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    if (state.isLoading) {
        LoadingState("Loading the academic calendar...")
        return
    }
    ScreenColumn {
        ScreenHeader("Academic Calendar", subtitle = "JCU Singapore 2026", onBack = onBack)

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            state.trimesters.forEach { t ->
                FilterChip(selected = t.code == state.selected.code, onClick = { onSelectTrimester(t.code) }, label = { Text(t.code) })
            }
        }

        val t = state.selected
        StudyCard(containerColor = MaterialTheme.colorScheme.primaryContainer) {
            Text(t.title, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
            Text("${t.studyPeriod} - ${t.durationText}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
        }
        StudyCard {
            SummaryRow("Orientation", t.orientation)
            SummaryRow("Teaching", t.teaching)
            SummaryRow("Census date", t.census)
            SummaryRow("Exams", t.exams)
            SummaryRow("Results", t.results)
        }

        state.months.forEach { month ->
            SectionTitle(month.title)
            StudyCard {
                month.events.forEach { event -> EventRow(event) }
            }
        }

        StudyCard {
            Text("Official Academic Calendar", style = MaterialTheme.typography.titleSmall)
            Text(
                "For official PDF downloads and full details, visit the JCU Singapore portal. Always check it for changes.",
                style = MaterialTheme.typography.bodyMedium
            )
            OutlinedButton(onClick = { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(OFFICIAL_CALENDAR_URL))) }) {
                Text("Open official calendar")
            }
        }
    }
}

@Composable
private fun SummaryRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun EventRow(event: CalendarEvent) {
    val (container, content) = eventColors(event.type)
    val date = formatDateRange(event.startDate, event.endDate)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .semantics(mergeDescendants = true) { contentDescription = "${event.type.label}: ${event.title}, $date" },
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(event.title, style = MaterialTheme.typography.titleSmall)
            Text(date, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        // The type is always written out, so colour is only a hint.
        Surface(color = container, contentColor = content, shape = RoundedCornerShape(50)) {
            Text(event.type.label, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
        }
    }
}

/** Theme-aware colours (fixes the hard-coded colours of Assessment 1, which ignored dark mode). */
@Composable
private fun eventColors(type: CalendarEventType): Pair<Color, Color> {
    val fb = StudyFlowTheme.feedback
    val cs = MaterialTheme.colorScheme
    return when (type) {
        CalendarEventType.EXAM, CalendarEventType.SUPP_EXAM -> fb.incorrectContainer to fb.onIncorrect
        CalendarEventType.RESULTS -> fb.correctContainer to fb.onCorrect
        CalendarEventType.ORIENTATION, CalendarEventType.CENSUS, CalendarEventType.DEADLINE -> cs.primaryContainer to cs.onPrimaryContainer
        CalendarEventType.TEACHING, CalendarEventType.STUDY_WEEK, CalendarEventType.PUBLIC_HOLIDAY -> cs.surfaceVariant to cs.onSurfaceVariant
    }
}
