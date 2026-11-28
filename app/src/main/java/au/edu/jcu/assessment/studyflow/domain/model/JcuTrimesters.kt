package au.edu.jcu.assessment.studyflow.domain.model

/** Static trimester descriptions carried over from the Assessment 1 calendar screen. */
object JcuTrimesters {
    val all: List<TrimesterInfo> = listOf(
        TrimesterInfo(
            code = "TR1S", studyPeriod = "SP51",
            title = "Trimester 1 2026 (TR1S)", durationText = "March 2026 – July 2026",
            orientation = "Mon 9 Mar – Fri 20 Mar 2026", teaching = "Mon 23 Mar – Sat 13 Jun 2026",
            census = "Thu 16 Apr 2026", exams = "Thu 11 Jun – Sat 13 Jun 2026", results = "Wed 24 Jun 2026"
        ),
        TrimesterInfo(
            code = "TR2", studyPeriod = "SP52",
            title = "Trimester 2 2026 (TR2)", durationText = "July 2026 – November 2026",
            orientation = "Mon 13 Jul – Fri 24 Jul 2026", teaching = "Mon 27 Jul – Sat 17 Oct 2026",
            census = "Thu 20 Aug 2026", exams = "Thu 15 Oct – Sat 17 Oct 2026", results = "Wed 28 Oct 2026"
        ),
        TrimesterInfo(
            code = "TR3", studyPeriod = "SP53",
            title = "Trimester 3 2026 (TR3)", durationText = "August 2026 – January 2027",
            orientation = "Mon 31 Aug – Fri 11 Sep 2026", teaching = "Mon 14 Sep – Sat 5 Dec 2026",
            census = "Thu 8 Oct 2026", exams = "Thu 3 Dec – Sat 5 Dec 2026", results = "Wed 18 Dec 2026"
        )
    )

    fun byCode(code: String): TrimesterInfo? = all.firstOrNull { it.code == code }
}
