package au.edu.jcu.assessment.studyflow.data.time

import android.os.SystemClock
import au.edu.jcu.assessment.studyflow.domain.time.MonotonicClock

/** Real implementation of [MonotonicClock] backed by Android's SystemClock. */
class AndroidMonotonicClock : MonotonicClock {
    override fun elapsedRealtimeMillis(): Long = SystemClock.elapsedRealtime()
}
