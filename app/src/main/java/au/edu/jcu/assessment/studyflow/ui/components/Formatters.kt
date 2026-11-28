package au.edu.jcu.assessment.studyflow.ui.components

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** "02:05" - used for quiz timers and results. */
fun formatClock(totalSeconds: Long): String {
    val s = totalSeconds.coerceAtLeast(0)
    return "%02d:%02d".format(Locale.US, s / 60, s % 60)
}

/** "1 h 05 min" / "12 min" / "0 min" - used for total study time. */
fun formatStudyTime(totalSeconds: Long): String {
    val minutes = (totalSeconds.coerceAtLeast(0) / 60)
    return if (minutes >= 60) "%d h %02d min".format(Locale.US, minutes / 60, minutes % 60) else "$minutes min"
}

/** Spoken-friendly version for screen readers: "2 minutes 5 seconds". */
fun speakDuration(totalSeconds: Long): String {
    val s = totalSeconds.coerceAtLeast(0)
    val m = s / 60
    val sec = s % 60
    return buildString {
        if (m > 0) append("$m minute${if (m == 1L) "" else "s"} ")
        append("$sec second${if (sec == 1L) "" else "s"}")
    }
}

private val dayFormat = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH)
private val dayShort = DateTimeFormatter.ofPattern("EEE d", Locale.ENGLISH)
private val monthYear = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)

fun formatDate(date: LocalDate): String = date.format(dayFormat)
fun formatDateRange(start: LocalDate, end: LocalDate): String =
    if (start == end) formatDate(start) else "${start.format(dayShort)} – ${end.format(dayFormat)}"
fun formatMonthYear(date: LocalDate): String = date.format(monthYear)
