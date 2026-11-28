package au.edu.jcu.assessment.studyflow.domain

import au.edu.jcu.assessment.studyflow.domain.logic.RevisionScheduler
import au.edu.jcu.assessment.studyflow.domain.model.RevisionCard
import au.edu.jcu.assessment.studyflow.domain.model.RevisionStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class RevisionSchedulerTest {

    private val scheduler = RevisionScheduler()
    private val today = LocalDate.of(2026, 11, 27)

    private fun card(interval: Int = 1, status: RevisionStatus = RevisionStatus.LEARNING, next: LocalDate = today) =
        RevisionCard(7, "q1", interval, next, status, timesReviewed = 2, lastReviewedOn = today.minusDays(3))

    @Test
    fun `intervals are 1 3 7 and 14 days`() {
        assertEquals(listOf(1, 3, 7, 14), RevisionScheduler.INTERVALS)
    }

    @Test
    fun `a missed question creates a card that is due today with a 1 day interval`() {
        val created = scheduler.newOrReset(null, "q1", today)
        assertEquals(0L, created.id)
        assertEquals("q1", created.questionId)
        assertEquals(1, created.intervalDays)
        assertEquals(today, created.nextReviewDate)
        assertEquals(RevisionStatus.LEARNING, created.status)
        assertEquals(0, created.timesReviewed)
        assertNull(created.lastReviewedOn)
    }

    @Test
    fun `missing an existing question resets that same card instead of creating a duplicate`() {
        val existing = card(interval = 14, status = RevisionStatus.MASTERED, next = today.plusDays(14))
        val reset = scheduler.newOrReset(existing, "q1", today)
        assertEquals(existing.id, reset.id)                  // same row: no duplicate
        assertEquals(1, reset.intervalDays)
        assertEquals(RevisionStatus.LEARNING, reset.status)  // mastered card is brought back
        assertEquals(today, reset.nextReviewDate)
        assertEquals(existing.timesReviewed, reset.timesReviewed) // history kept
        assertEquals(existing.lastReviewedOn, reset.lastReviewedOn)
    }

    @Test
    fun `I Know This moves along 1 to 3 to 7 to 14 days`() {
        var c = card(interval = 1)
        c = scheduler.knowThis(c, today)
        assertEquals(3, c.intervalDays); assertEquals(today.plusDays(3), c.nextReviewDate); assertEquals(RevisionStatus.LEARNING, c.status)
        c = scheduler.knowThis(c, today)
        assertEquals(7, c.intervalDays); assertEquals(today.plusDays(7), c.nextReviewDate); assertEquals(RevisionStatus.LEARNING, c.status)
        c = scheduler.knowThis(c, today)
        assertEquals(14, c.intervalDays); assertEquals(today.plusDays(14), c.nextReviewDate); assertEquals(RevisionStatus.LEARNING, c.status)
    }

    @Test
    fun `knowing a card at the final 14 day interval masters it`() {
        val mastered = scheduler.knowThis(card(interval = 14), today)
        assertEquals(RevisionStatus.MASTERED, mastered.status)
        assertEquals(14, mastered.intervalDays)
        assertEquals(today.plusDays(14), mastered.nextReviewDate)
    }

    @Test
    fun `Review Again resets any interval back to 1 day tomorrow`() {
        val again = scheduler.reviewAgain(card(interval = 7), today)
        assertEquals(1, again.intervalDays)
        assertEquals(today.plusDays(1), again.nextReviewDate)
        assertEquals(RevisionStatus.LEARNING, again.status)
    }

    @Test
    fun `every review updates the counters`() {
        val known = scheduler.knowThis(card(), today)
        assertEquals(3, known.timesReviewed)
        assertEquals(today, known.lastReviewedOn)
        val again = scheduler.reviewAgain(card(), today)
        assertEquals(3, again.timesReviewed)
        assertEquals(today, again.lastReviewedOn)
    }

    @Test
    fun `an unexpected interval is treated as the first step`() {
        assertEquals(3, scheduler.knowThis(card(interval = 2), today).intervalDays)
    }

    @Test
    fun `isDue is true for today and overdue learning cards only`() {
        assertTrue(scheduler.isDue(card(next = today), today))
        assertTrue(scheduler.isDue(card(next = today.minusDays(5)), today))
        assertFalse(scheduler.isDue(card(next = today.plusDays(1)), today))
        assertFalse(scheduler.isDue(card(status = RevisionStatus.MASTERED, next = today.minusDays(1)), today))
    }
}
