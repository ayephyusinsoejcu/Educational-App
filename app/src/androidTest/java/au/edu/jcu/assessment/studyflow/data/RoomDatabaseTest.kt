package au.edu.jcu.assessment.studyflow.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import au.edu.jcu.assessment.studyflow.data.local.Converters
import au.edu.jcu.assessment.studyflow.data.local.StudyFlowDatabase
import au.edu.jcu.assessment.studyflow.data.local.entity.RevisionCardEntity
import au.edu.jcu.assessment.studyflow.data.remote.QuizRemoteDataSource
import au.edu.jcu.assessment.studyflow.data.repository.CalendarRepositoryImpl
import au.edu.jcu.assessment.studyflow.data.repository.LearningHistoryRepositoryImpl
import au.edu.jcu.assessment.studyflow.data.repository.QuizRepositoryImpl
import au.edu.jcu.assessment.studyflow.data.repository.RecommendationRepositoryImpl
import au.edu.jcu.assessment.studyflow.data.repository.RevisionRepositoryImpl
import au.edu.jcu.assessment.studyflow.data.repository.StatisticsRepositoryImpl
import au.edu.jcu.assessment.studyflow.data.repository.StudySessionRepositoryImpl
import au.edu.jcu.assessment.studyflow.domain.logic.DifficultyRecommender
import au.edu.jcu.assessment.studyflow.domain.logic.RevisionScheduler
import au.edu.jcu.assessment.studyflow.domain.model.CalendarEventType
import au.edu.jcu.assessment.studyflow.domain.model.Difficulty
import au.edu.jcu.assessment.studyflow.domain.model.QuestionSource
import au.edu.jcu.assessment.studyflow.domain.model.QuizConfig
import au.edu.jcu.assessment.studyflow.domain.model.QuizLoadFailure
import au.edu.jcu.assessment.studyflow.domain.model.QuizLoadResult
import au.edu.jcu.assessment.studyflow.domain.model.RevisionStatus
import au.edu.jcu.assessment.studyflow.domain.model.StatsPeriod
import au.edu.jcu.assessment.studyflow.domain.model.Subjects
import au.edu.jcu.assessment.studyflow.fakes.FakeMonotonicClock
import au.edu.jcu.assessment.studyflow.fakes.FakeOpenTriviaApi
import au.edu.jcu.assessment.studyflow.fakes.TestData
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.IOException
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Runs on a device/emulator with a real (in-memory) Room database. Nothing touches the internet:
 * the Open Trivia API is replaced by [FakeOpenTriviaApi].
 */
@RunWith(AndroidJUnit4::class)
class RoomDatabaseTest {

    private lateinit var db: StudyFlowDatabase
    private lateinit var api: FakeOpenTriviaApi
    private lateinit var quizRepository: QuizRepositoryImpl
    private lateinit var revisionRepository: RevisionRepositoryImpl
    private lateinit var statisticsRepository: StatisticsRepositoryImpl

    private val zone = ZoneId.of("Asia/Singapore")
    private val now = Instant.parse("2026-11-27T02:00:00Z") // Friday 27 Nov 2026, 10:00 in Singapore
    private val clock = Clock.fixed(now, zone)
    private val today = LocalDate.of(2026, 11, 27)
    private val scheduler = RevisionScheduler()
    private val q = TestData.threeQuestions
    private val cs = Subjects.InformationTechnology

    @Before fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, StudyFlowDatabase::class.java).allowMainThreadQueries().build()
        api = FakeOpenTriviaApi()
        quizRepository = QuizRepositoryImpl(db, QuizRemoteDataSource(api, FakeMonotonicClock(), minIntervalMillis = 0), scheduler, clock)
        revisionRepository = RevisionRepositoryImpl(db, scheduler, clock)
        statisticsRepository = StatisticsRepositoryImpl(db, clock)
    }

    @After fun tearDown() {
        db.close()
    }

    private fun config(count: Int = 3, savedOnly: Boolean = false) = QuizConfig(cs, Difficulty.EASY, count, savedOnly)

    // ================= saving sessions and answers =================

    @Test fun savingAQuizStoresTheSessionAndEveryAnswer() = runBlocking {
        val id = quizRepository.saveCompletedQuiz(TestData.completedQuiz(listOf(q[0] to true, q[1] to true, q[2] to false)))
        assertTrue(id > 0)

        val result = quizRepository.getQuizResult(id)!!
        assertEquals(3, result.summary.totalQuestions)
        assertEquals(2, result.summary.correctAnswers)
        assertEquals(67, result.summary.accuracyPercent)
        assertEquals(75L, result.summary.durationSeconds)
        assertEquals("Information Technology", result.summary.categoryName)
        assertEquals(Difficulty.EASY, result.summary.difficulty)
        assertEquals(now, result.summary.completedAt)
        assertEquals(q.map { it.id }, result.answers.map { it.question.id })
        assertEquals(1, result.mistakes.size)
        assertEquals(q[2].id, result.mistakes.single().question.id)
    }

    @Test fun answerRecordsKeepTheSelectedAnswerAndCorrectness() = runBlocking {
        val id = quizRepository.saveCompletedQuiz(TestData.completedQuiz(listOf(q[0] to true, q[1] to false)))
        val records = db.quizDao().getAnswers(id)
        assertEquals(2, records.size)
        assertEquals("Central Processing Unit", records[0].selectedAnswer)
        assertTrue(records[0].isCorrect)
        assertEquals("Swift", records[1].selectedAnswer)
        assertFalse(records[1].isCorrect)
        assertTrue(records.all { it.quizSessionId == id })
    }

    @Test fun unknownSessionReturnsNull() = runBlocking {
        assertNull(quizRepository.getQuizResult(999))
    }

    @Test fun historyListsNewestFirst() = runBlocking {
        quizRepository.saveCompletedQuiz(TestData.completedQuiz(listOf(q[0] to true), completedAt = now.minusSeconds(3_600)))
        quizRepository.saveCompletedQuiz(TestData.completedQuiz(listOf(q[1] to true), completedAt = now))
        val history = quizRepository.observeHistory().first()
        assertEquals(2, history.size)
        assertTrue(history[0].completedAt.isAfter(history[1].completedAt))
    }

    @Test fun aFailureInTheMiddleOfSavingRollsEverythingBack() = runBlocking {
        // The same question twice in one quiz breaks the unique (session, question) index on the 2nd answer.
        val broken = TestData.completedQuiz(listOf(q[0] to false, q[0] to false))
        try {
            quizRepository.saveCompletedQuiz(broken)
            fail("expected the duplicate answer to be rejected")
        } catch (expected: Exception) {
            // expected
        }
        assertTrue("session must not be left behind", quizRepository.observeHistory().first().isEmpty())
        assertEquals("no revision card for a rolled-back quiz", 0, db.revisionDao().observeTotalCount().first())
    }

    // ================= revision cards =================

    @Test fun missedQuestionsCreateOneFlashcardEvenWhenMissedAgain() = runBlocking {
        quizRepository.saveCompletedQuiz(TestData.completedQuiz(listOf(q[0] to false, q[1] to true)))
        assertEquals(1, db.revisionDao().observeTotalCount().first())

        quizRepository.saveCompletedQuiz(TestData.completedQuiz(listOf(q[0] to false), completedAt = now.plusSeconds(60)))
        assertEquals("no duplicate card for the same question", 1, db.revisionDao().observeTotalCount().first())

        val due = revisionRepository.observeDueCards().first()
        assertEquals(1, due.size)
        assertEquals(q[0].id, due.single().question.id)
        assertEquals(1, due.single().card.intervalDays)
        assertEquals(today, due.single().card.nextReviewDate)
    }

    @Test fun correctAnswersDoNotCreateFlashcards() = runBlocking {
        quizRepository.saveCompletedQuiz(TestData.completedQuiz(listOf(q[0] to true, q[1] to true)))
        assertEquals(0, db.revisionDao().observeTotalCount().first())
    }

    @Test fun reviewingMovesTheCardAlongTheSchedule() = runBlocking {
        quizRepository.saveCompletedQuiz(TestData.completedQuiz(listOf(q[0] to false)))
        val cardId = revisionRepository.observeDueCards().first().single().card.id

        revisionRepository.review(cardId, knewIt = true)
        val card = db.revisionDao().getById(cardId)!!
        assertEquals(3, card.intervalDays)
        assertEquals(today.plusDays(3), card.nextReviewDate)
        assertEquals(today, card.lastReviewedOn)
        assertEquals(1, card.timesReviewed)
        assertTrue("no longer due today", revisionRepository.observeDueCards().first().isEmpty())

        val summary = revisionRepository.observeSummary().first()
        assertEquals(0, summary.dueToday)
        assertEquals(1, summary.reviewedToday)
        assertEquals(1, summary.totalCards)
    }

    @Test fun reviewAgainResetsTheIntervalToOneDay() = runBlocking {
        quizRepository.saveCompletedQuiz(TestData.completedQuiz(listOf(q[0] to false)))
        val cardId = revisionRepository.observeDueCards().first().single().card.id
        revisionRepository.review(cardId, knewIt = true)  // now 3 days
        revisionRepository.review(cardId, knewIt = false) // back to 1 day
        val card = db.revisionDao().getById(cardId)!!
        assertEquals(1, card.intervalDays)
        assertEquals(today.plusDays(1), card.nextReviewDate)
    }

    @Test fun onlyDueLearningCardsAreReturned() = runBlocking {
        db.quizDao().insertQuestions(q.map { it.toEntityForTest() })
        db.revisionDao().upsert(
            listOf(
                RevisionCardEntity(questionId = q[0].id, intervalDays = 1, nextReviewDate = today, status = RevisionStatus.LEARNING),
                RevisionCardEntity(questionId = q[1].id, intervalDays = 3, nextReviewDate = today.plusDays(1), status = RevisionStatus.LEARNING),
                RevisionCardEntity(questionId = q[2].id, intervalDays = 14, nextReviewDate = today.minusDays(2), status = RevisionStatus.MASTERED)
            )
        )
        val due = revisionRepository.observeDueCards().first()
        assertEquals(listOf(q[0].id), due.map { it.question.id })
        val summary = revisionRepository.observeSummary().first()
        assertEquals(1, summary.dueToday)
        assertEquals(3, summary.totalCards)
        assertEquals(1, summary.masteredCards)
    }

    @Test fun masteredCardComesBackWhenMissedAgain() = runBlocking {
        db.quizDao().insertQuestions(listOf(q[0].toEntityForTest()))
        db.revisionDao().upsert(listOf(RevisionCardEntity(questionId = q[0].id, intervalDays = 14, nextReviewDate = today.plusDays(14), status = RevisionStatus.MASTERED, timesReviewed = 4)))
        quizRepository.saveCompletedQuiz(TestData.completedQuiz(listOf(q[0] to false)))
        val card = db.revisionDao().getByQuestionIds(listOf(q[0].id)).single()
        assertEquals(RevisionStatus.LEARNING, card.status)
        assertEquals(4, card.timesReviewed)
        assertEquals(1, db.revisionDao().observeTotalCount().first())
    }

    // ================= statistics =================

    @Test fun emptyDatabaseGivesNoPercentagesAndNoCrash() = runBlocking {
        val stats = statisticsRepository.observeStatistics(StatsPeriod.ALL).first()
        assertEquals(0, stats.totalAnswered)
        assertNull(stats.accuracyPercent)
        assertNull(stats.averageScorePercent)
        assertFalse(stats.hasData)
        assertEquals(7, stats.weeklyActivity.size)
    }

    @Test fun overallAccuracySubjectAccuracyAndAverageScoreComeFromSavedRecords() = runBlocking {
        val maths = (1..4).map { TestData.question("Maths question $it", categoryId = Subjects.Mathematics.id) }
        val csQuestions = (1..4).map { TestData.question("CS question $it") }
        quizRepository.saveCompletedQuiz(TestData.completedQuiz(csQuestions.mapIndexed { i, qu -> qu to (i < 3) })) // 3/4
        quizRepository.saveCompletedQuiz(
            TestData.completedQuiz(maths.mapIndexed { i, qu -> qu to (i < 1) }, categoryId = Subjects.Mathematics.id, completedAt = now.plusSeconds(10)) // 1/4
        )
        val stats = statisticsRepository.observeStatistics(StatsPeriod.ALL).first()

        assertEquals(2, stats.completedQuizzes)
        assertEquals(8, stats.totalAnswered)
        assertEquals(4, stats.correctAnswers)
        assertEquals(4, stats.incorrectAnswers)
        assertEquals(50, stats.accuracyPercent)
        assertEquals(50, stats.averageScorePercent) // (75% + 25%) / 2
        assertEquals(listOf("Information Technology", "Mathematics"), stats.subjects.map { it.categoryName })
        assertEquals(75, stats.subjects.first { it.categoryId == cs.id }.accuracyPercent)
        assertEquals("Information Technology", stats.strongestSubject?.categoryName)
        assertEquals("Mathematics", stats.weakestSubject?.categoryName)
        assertEquals(2, stats.recentQuizzes.size)
        assertEquals("missed questions create cards, but none were reviewed yet", 0, stats.flashcardsReviewed)
    }

    @Test fun periodFiltersIncludeOnlyTheRightQuizzes() = runBlocking {
        val old = (1..2).map { TestData.question("Old $it") }
        val mid = (1..3).map { TestData.question("Mid $it") }
        val fresh = (1..4).map { TestData.question("Fresh $it") }
        quizRepository.saveCompletedQuiz(TestData.completedQuiz(old.map { it to true }, completedAt = now.minusSeconds(40L * 86_400)))
        quizRepository.saveCompletedQuiz(TestData.completedQuiz(mid.map { it to true }, completedAt = now.minusSeconds(15L * 86_400)))
        quizRepository.saveCompletedQuiz(TestData.completedQuiz(fresh.map { it to true }, completedAt = now.minusSeconds(86_400)))

        assertEquals(4, statisticsRepository.observeStatistics(StatsPeriod.WEEK).first().totalAnswered)
        assertEquals(7, statisticsRepository.observeStatistics(StatsPeriod.MONTH).first().totalAnswered)
        assertEquals(9, statisticsRepository.observeStatistics(StatsPeriod.ALL).first().totalAnswered)
    }

    @Test fun weeklyActivityShowsQuestionsPerDay() = runBlocking {
        val a = (1..3).map { TestData.question("Today $it") }
        val b = (1..5).map { TestData.question("TwoDaysAgo $it") }
        quizRepository.saveCompletedQuiz(TestData.completedQuiz(a.map { it to true }, completedAt = now))
        quizRepository.saveCompletedQuiz(TestData.completedQuiz(b.map { it to true }, completedAt = now.minusSeconds(2 * 86_400)))
        val week = statisticsRepository.observeStatistics(StatsPeriod.WEEK).first().weeklyActivity
        assertEquals(7, week.size)
        assertEquals(3, week.last().questionsAnswered)
        assertEquals(today.minusDays(2), week[4].date)
        assertEquals(5, week[4].questionsAnswered)
        assertEquals(8, week.sumOf { it.questionsAnswered })
    }

    @Test fun focusSessionsAddUpToTotalStudyTime() = runBlocking {
        val repo = StudySessionRepositoryImpl(db, clock)
        repo.recordFocusSession(1_500)
        repo.recordFocusSession(900)
        repo.recordFocusSession(0) // ignored
        assertEquals(2_400L, statisticsRepository.observeStatistics(StatsPeriod.ALL).first().studySeconds)
    }

    @Test fun questionsAnsweredTodayOnlyCountsToday() = runBlocking {
        val todayQs = (1..3).map { TestData.question("T $it") }
        val yesterdayQs = (1..4).map { TestData.question("Y $it") }
        quizRepository.saveCompletedQuiz(TestData.completedQuiz(todayQs.map { it to true }, completedAt = now))
        quizRepository.saveCompletedQuiz(TestData.completedQuiz(yesterdayQs.map { it to true }, completedAt = now.minusSeconds(86_400)))
        assertEquals(3, statisticsRepository.observeQuestionsAnsweredToday().first())
    }

    // ================= deleting learning history =================

    @Test fun deletingHistoryRemovesLearningDataButKeepsSavedQuestions() = runBlocking {
        quizRepository.saveCompletedQuiz(TestData.completedQuiz(listOf(q[0] to false, q[1] to true)))
        StudySessionRepositoryImpl(db, clock).recordFocusSession(1_500)
        assertEquals(1, db.revisionDao().observeTotalCount().first())

        LearningHistoryRepositoryImpl(db).deleteAllLearningHistory()

        assertTrue(quizRepository.observeHistory().first().isEmpty())
        assertEquals(0, db.revisionDao().observeTotalCount().first())
        val stats = statisticsRepository.observeStatistics(StatsPeriod.ALL).first()
        assertEquals(0, stats.totalAnswered)
        assertEquals(0L, stats.studySeconds)
        assertEquals("cached questions are not personal data and stay", 2, db.quizDao().countCached(cs.id, Difficulty.EASY))
    }

    @Test fun deletingEmptyHistoryIsHarmless() = runBlocking {
        LearningHistoryRepositoryImpl(db).deleteAllLearningHistory()
        assertTrue(quizRepository.observeHistory().first().isEmpty())
    }

    // ================= question cache and offline learning =================

    @Test fun onlineQuestionsAreCachedWithoutDuplicates() = runBlocking {
        api.respondWith(q)
        val first = quizRepository.loadQuestions(config())
        assertTrue(first is QuizLoadResult.Success)
        assertEquals(QuestionSource.ONLINE, (first as QuizLoadResult.Success).source)
        assertEquals(3, db.quizDao().countCached(cs.id, Difficulty.EASY))

        quizRepository.loadQuestions(config()) // same questions again
        assertEquals("duplicates are ignored", 3, db.quizDao().countCached(cs.id, Difficulty.EASY))
        assertEquals(3, quizRepository.observeSavedQuestionCount(cs.id, Difficulty.EASY).first())
    }

    @Test fun whenOfflineSavedQuestionsAreUsedAndTheStudentIsToldWhy() = runBlocking {
        api.respondWith(q)
        quizRepository.loadQuestions(config())
        api.failure = IOException("no network")

        val result = quizRepository.loadQuestions(config()) as QuizLoadResult.Success
        assertEquals(QuestionSource.SAVED, result.source)
        assertEquals(3, result.questions.size)
        assertTrue(result.notice!!.contains("offline"))
    }

    @Test fun whenRateLimitedSavedQuestionsAreUsed() = runBlocking {
        api.respondWith(q)
        quizRepository.loadQuestions(config())
        api.respondWith(emptyList(), code = 5)
        val result = quizRepository.loadQuestions(config()) as QuizLoadResult.Success
        assertEquals(QuestionSource.SAVED, result.source)
        assertTrue(result.notice!!.contains("busy"))
    }

    @Test fun offlineWithNothingSavedGivesAClearFailure() = runBlocking {
        api.failure = IOException("no network")
        val result = quizRepository.loadQuestions(config()) as QuizLoadResult.Failure
        assertEquals(QuizLoadFailure.NO_CONNECTION_AND_NO_SAVED, result.reason)
        assertTrue(result.message.contains("No internet connection"))
    }

    @Test fun tooFewSavedQuestionsIsAFailureNotAMicroQuiz() = runBlocking {
        api.respondWith(q.take(2))
        quizRepository.loadQuestions(config(count = 2))
        api.failure = IOException("no network")
        val result = quizRepository.loadQuestions(config()) as QuizLoadResult.Failure
        assertEquals(QuizLoadFailure.NO_CONNECTION_AND_NO_SAVED, result.reason)
    }

    @Test fun fewerSavedQuestionsThanRequestedGivesAShorterQuizWithANotice() = runBlocking {
        api.respondWith(q)
        quizRepository.loadQuestions(config())
        api.failure = IOException("no network")
        val result = quizRepository.loadQuestions(config(count = 10)) as QuizLoadResult.Success
        assertEquals(3, result.questions.size)
        assertTrue(result.notice!!.contains("shorter"))
    }

    @Test fun practiseSavedOnlyNeverCallsTheNetwork() = runBlocking {
        api.respondWith(q)
        quizRepository.loadQuestions(config())
        val callsBefore = api.calls
        val result = quizRepository.loadQuestions(config(savedOnly = true)) as QuizLoadResult.Success
        assertEquals(callsBefore, api.calls)
        assertEquals(QuestionSource.SAVED, result.source)
        assertNull(result.notice)
    }

    @Test fun practiseSavedOnlyWithNothingSavedExplainsWhatToDo() = runBlocking {
        val result = quizRepository.loadQuestions(config(savedOnly = true)) as QuizLoadResult.Failure
        assertEquals(QuizLoadFailure.INSUFFICIENT_SAVED, result.reason)
        assertEquals(0, api.calls)
    }

    @Test fun noQuestionsForThisChoiceWithNothingSavedIsReportedClearly() = runBlocking {
        api.respondWith(emptyList(), code = 1)
        val result = quizRepository.loadQuestions(config()) as QuizLoadResult.Failure
        assertEquals(QuizLoadFailure.NOT_ENOUGH_QUESTIONS, result.reason)
    }

    @Test fun cacheCleanupNeverRemovesQuestionsThatHistoryNeeds() = runBlocking {
        quizRepository.saveCompletedQuiz(TestData.completedQuiz(listOf(q[0] to false)))      // q[0]: answered + flashcard
        db.quizDao().insertQuestions(listOf(q[1].toEntityForTest(), q[2].toEntityForTest())) // unused cache entries
        db.quizDao().trimCache(before = now.plusSeconds(86_400))
        assertEquals("only the answered question remains", 1, db.quizDao().countCached(cs.id, Difficulty.EASY))
        assertNotNull(quizRepository.getQuizResult(1))
    }

    // ================= adaptive recommendation connected to Room =================

    @Test fun recommendationIsIntroductoryUntilEnoughAnswersAreSaved() = runBlocking {
        val repo = RecommendationRepositoryImpl(db, DifficultyRecommender())
        assertEquals(Difficulty.MEDIUM, repo.observeRecommendation().first().overall.difficulty)
        assertNull(repo.observeRecommendation().first().overall.accuracyPercent)

        val ten = (1..10).map { TestData.question("Rec $it") }
        quizRepository.saveCompletedQuiz(TestData.completedQuiz(ten.map { it to true }))
        val after = repo.observeRecommendation().first()
        assertEquals(Difficulty.HARD, after.overall.difficulty)
        assertEquals(100, after.overall.accuracyPercent)
    }

    // ================= calendar and converters =================

    @Test fun calendarIsSeededOnceAndFindsTheNextExamPeriod() = runBlocking {
        val repo = CalendarRepositoryImpl(db, clock)
        repo.ensureSeeded()
        val count = repo.observeEvents().first().size
        assertTrue(count > 40)
        repo.ensureSeeded() // second call must not duplicate
        assertEquals(count, repo.observeEvents().first().size)

        val exam = repo.observeNextExam().first()!!
        assertEquals(CalendarEventType.EXAM, exam.type)
        assertEquals("TR3", exam.trimesterCode)
        assertEquals(LocalDate.of(2026, 12, 3), exam.startDate)
        assertEquals(LocalDate.of(2026, 12, 5), exam.endDate)
    }

    @Test fun typeConvertersRoundTripAndHandleNull() {
        val c = Converters()
        val list = listOf("a, with comma", "b \"quoted\"", "c")
        assertEquals(list, c.jsonToList(c.listToJson(list)))
        assertEquals(now, c.longToInstant(c.instantToLong(now)))
        assertEquals(today, c.longToDate(c.dateToLong(today)))
        assertNull(c.instantToLong(null)); assertNull(c.longToInstant(null))
        assertNull(c.dateToLong(null)); assertNull(c.longToDate(null))
        assertNull(c.listToJson(null)); assertNull(c.jsonToList(null))
    }

    private fun au.edu.jcu.assessment.studyflow.domain.model.Question.toEntityForTest() =
        au.edu.jcu.assessment.studyflow.data.local.entity.QuestionEntity(
            id = id, text = text, categoryId = categoryId, difficulty = difficulty,
            correctAnswer = correctAnswer, incorrectAnswers = incorrectAnswers, cachedAt = now.minusSeconds(86_400 * 100)
        )
}
