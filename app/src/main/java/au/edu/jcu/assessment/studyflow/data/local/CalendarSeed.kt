package au.edu.jcu.assessment.studyflow.data.local

import au.edu.jcu.assessment.studyflow.data.local.entity.CalendarEventEntity
import au.edu.jcu.assessment.studyflow.domain.model.CalendarEventType
import java.time.LocalDate

/**
 * JCU Singapore 2026 academic calendar, converted from the Assessment 1 hard-coded strings into real dates.
 * Inserted into Room once (see CalendarRepositoryImpl.ensureSeeded). Weekday labels were verified against the dates.
 */
object CalendarSeed {
    val events: List<CalendarEventEntity> = listOf(
        event("TR1S", "Orientation", 2026, 3, 9, 2026, 3, 20, CalendarEventType.ORIENTATION),
        event("TR1S", "Trimester 1 Begins", 2026, 3, 23, 2026, 3, 23, CalendarEventType.TEACHING),
        event("TR1S", "Enrolments Close", 2026, 3, 29, 2026, 3, 29, CalendarEventType.DEADLINE),
        event("TR1S", "Public Holiday: Good Friday", 2026, 4, 3, 2026, 4, 3, CalendarEventType.PUBLIC_HOLIDAY),
        event("TR1S", "Census Date", 2026, 4, 16, 2026, 4, 16, CalendarEventType.CENSUS),
        event("TR1S", "Mid-Trimester Recess / Study Week", 2026, 4, 27, 2026, 4, 30, CalendarEventType.STUDY_WEEK),
        event("TR1S", "Public Holiday: Labour Day", 2026, 5, 1, 2026, 5, 1, CalendarEventType.PUBLIC_HOLIDAY),
        event("TR1S", "Last Withdrawal without Academic Penalty", 2026, 5, 1, 2026, 5, 1, CalendarEventType.DEADLINE),
        event("TR1S", "Last Date to Withdraw in MyStudent Portal", 2026, 5, 23, 2026, 5, 23, CalendarEventType.DEADLINE),
        event("TR1S", "Study Vacation", 2026, 6, 6, 2026, 6, 10, CalendarEventType.STUDY_WEEK),
        event("TR1S", "Exam Period", 2026, 6, 11, 2026, 6, 13, CalendarEventType.EXAM),
        event("TR1S", "Trimester 1 Ends", 2026, 6, 13, 2026, 6, 13, CalendarEventType.TEACHING),
        event("TR1S", "Results Published", 2026, 6, 24, 2026, 6, 24, CalendarEventType.RESULTS),
        event("TR1S", "Deferred & Supplementary Exams", 2026, 7, 13, 2026, 7, 18, CalendarEventType.SUPP_EXAM),
        event("TR2", "Orientation", 2026, 7, 13, 2026, 7, 24, CalendarEventType.ORIENTATION),
        event("TR2", "Trimester 2 Begins", 2026, 7, 27, 2026, 7, 27, CalendarEventType.TEACHING),
        event("TR2", "Enrolments Close", 2026, 8, 2, 2026, 8, 2, CalendarEventType.DEADLINE),
        event("TR2", "Public Holiday: National Day (Observed)", 2026, 8, 10, 2026, 8, 10, CalendarEventType.PUBLIC_HOLIDAY),
        event("TR2", "Census Date", 2026, 8, 20, 2026, 8, 20, CalendarEventType.CENSUS),
        event("TR2", "Mid-Trimester Recess / Study Week", 2026, 8, 31, 2026, 8, 31, CalendarEventType.STUDY_WEEK),
        event("TR2", "Mid-Trimester Recess / Study Week", 2026, 9, 1, 2026, 9, 4, CalendarEventType.STUDY_WEEK),
        event("TR2", "Last Withdrawal without Academic Penalty", 2026, 9, 4, 2026, 9, 4, CalendarEventType.DEADLINE),
        event("TR2", "Last Date to Withdraw in MyStudent Portal", 2026, 9, 26, 2026, 9, 26, CalendarEventType.DEADLINE),
        event("TR2", "Study Vacation", 2026, 10, 10, 2026, 10, 14, CalendarEventType.STUDY_WEEK),
        event("TR2", "Exam Period", 2026, 10, 15, 2026, 10, 17, CalendarEventType.EXAM),
        event("TR2", "Trimester 2 Ends", 2026, 10, 17, 2026, 10, 17, CalendarEventType.TEACHING),
        event("TR2", "Results Published", 2026, 10, 28, 2026, 10, 28, CalendarEventType.RESULTS),
        event("TR2", "Deferred & Supplementary Exams", 2026, 11, 9, 2026, 11, 14, CalendarEventType.SUPP_EXAM),
        event("TR3", "Public Holiday: National Day (Observed)", 2026, 8, 10, 2026, 8, 10, CalendarEventType.PUBLIC_HOLIDAY),
        event("TR3", "Orientation", 2026, 8, 31, 2026, 8, 31, CalendarEventType.ORIENTATION),
        event("TR3", "Orientation", 2026, 9, 1, 2026, 9, 11, CalendarEventType.ORIENTATION),
        event("TR3", "Trimester 3 Begins", 2026, 9, 14, 2026, 9, 14, CalendarEventType.TEACHING),
        event("TR3", "Enrolments Close", 2026, 9, 20, 2026, 9, 20, CalendarEventType.DEADLINE),
        event("TR3", "Census Date", 2026, 10, 8, 2026, 10, 8, CalendarEventType.CENSUS),
        event("TR3", "Study Week", 2026, 10, 19, 2026, 10, 23, CalendarEventType.STUDY_WEEK),
        event("TR3", "Last Withdrawal without Academic Penalty", 2026, 10, 23, 2026, 10, 23, CalendarEventType.DEADLINE),
        event("TR3", "Public Holiday: Deepavali (Observed)", 2026, 11, 9, 2026, 11, 9, CalendarEventType.PUBLIC_HOLIDAY),
        event("TR3", "Last Date to Withdraw in MyStudent Portal", 2026, 11, 21, 2026, 11, 21, CalendarEventType.DEADLINE),
        event("TR3", "Study Vacation", 2026, 11, 28, 2026, 11, 30, CalendarEventType.STUDY_WEEK),
        event("TR3", "Study Vacation", 2026, 12, 1, 2026, 12, 2, CalendarEventType.STUDY_WEEK),
        event("TR3", "Exam Period", 2026, 12, 3, 2026, 12, 5, CalendarEventType.EXAM),
        event("TR3", "Trimester 3 Ends", 2026, 12, 5, 2026, 12, 5, CalendarEventType.TEACHING),
        event("TR3", "Results Published", 2026, 12, 18, 2026, 12, 18, CalendarEventType.RESULTS),
        event("TR3", "Public Holiday: Christmas Day", 2026, 12, 25, 2026, 12, 25, CalendarEventType.PUBLIC_HOLIDAY),
        event("TR3", "Public Holiday: New Year's Day", 2027, 1, 1, 2027, 1, 1, CalendarEventType.PUBLIC_HOLIDAY),
        event("TR3", "Deferred & Supplementary Exams", 2027, 1, 11, 2027, 1, 16, CalendarEventType.SUPP_EXAM)
    )

    private fun event(trimester: String, title: String, y1: Int, m1: Int, d1: Int, y2: Int, m2: Int, d2: Int, type: CalendarEventType) =
        CalendarEventEntity(title = title, startDate = LocalDate.of(y1, m1, d1), endDate = LocalDate.of(y2, m2, d2), type = type, trimesterCode = trimester)
}
