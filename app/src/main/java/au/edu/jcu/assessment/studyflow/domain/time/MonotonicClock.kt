package au.edu.jcu.assessment.studyflow.domain.time

/**
 * Milliseconds since boot that never jumps backwards (unlike the wall clock).
 * Used for quiz durations, the focus timer and API rate limiting.
 * Hiding it behind an interface lets unit tests control time.
 */
fun interface MonotonicClock {
    fun elapsedRealtimeMillis(): Long
}
