package au.edu.jcu.assessment.studyflow.domain.logic

import au.edu.jcu.assessment.studyflow.domain.model.RevisionCard
import au.edu.jcu.assessment.studyflow.domain.model.RevisionStatus
import java.time.LocalDate

/**
 * Simple spaced repetition: review gaps of 1, 3, 7 and 14 days.
 *
 * Rules (all pure functions of the inputs, so they are easy to test):
 *  - Missing a question in a quiz creates a card (or resets an existing one) that is due TODAY,
 *    so the student can practise it while it is fresh. Its interval is 1 day.
 *  - "Review Again" resets the interval to 1 day and schedules the card for tomorrow.
 *  - "I Know This" moves to the next interval (1 -> 3 -> 7 -> 14) and schedules the card that many days ahead.
 *  - Knowing a card that is already at 14 days marks it MASTERED; mastered cards stop appearing
 *    until the student misses that question again in a quiz.
 */
class RevisionScheduler {

    fun newOrReset(existing: RevisionCard?, questionId: String, today: LocalDate): RevisionCard =
        RevisionCard(
            id = existing?.id ?: 0L,
            questionId = questionId,
            intervalDays = INTERVALS.first(),
            nextReviewDate = today,
            status = RevisionStatus.LEARNING,
            timesReviewed = existing?.timesReviewed ?: 0,
            lastReviewedOn = existing?.lastReviewedOn
        )

    fun reviewAgain(card: RevisionCard, today: LocalDate): RevisionCard =
        card.copy(
            intervalDays = INTERVALS.first(),
            nextReviewDate = today.plusDays(INTERVALS.first().toLong()),
            status = RevisionStatus.LEARNING,
            timesReviewed = card.timesReviewed + 1,
            lastReviewedOn = today
        )

    fun knowThis(card: RevisionCard, today: LocalDate): RevisionCard {
        val currentIndex = INTERVALS.indexOf(card.intervalDays).let { if (it < 0) 0 else it }
        val isLastStep = currentIndex >= INTERVALS.lastIndex
        val nextInterval = INTERVALS[minOf(currentIndex + 1, INTERVALS.lastIndex)]
        return card.copy(
            intervalDays = nextInterval,
            nextReviewDate = today.plusDays(nextInterval.toLong()),
            status = if (isLastStep) RevisionStatus.MASTERED else RevisionStatus.LEARNING,
            timesReviewed = card.timesReviewed + 1,
            lastReviewedOn = today
        )
    }

    fun isDue(card: RevisionCard, today: LocalDate): Boolean =
        card.status == RevisionStatus.LEARNING && !card.nextReviewDate.isAfter(today)

    companion object {
        val INTERVALS: List<Int> = listOf(1, 3, 7, 14)
    }
}
