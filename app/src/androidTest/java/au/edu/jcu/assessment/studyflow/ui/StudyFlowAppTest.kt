package au.edu.jcu.assessment.studyflow.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.assertDoesNotExist
import androidx.compose.ui.test.assertExists
import androidx.compose.ui.test.assertIsDisplayed
import androidx.test.ext.junit.runners.AndroidJUnit4
import au.edu.jcu.assessment.studyflow.domain.logic.StatisticsCalculator
import au.edu.jcu.assessment.studyflow.domain.model.CalendarEvent
import au.edu.jcu.assessment.studyflow.domain.model.CalendarEventType
import au.edu.jcu.assessment.studyflow.domain.model.DefaultDifficulty
import au.edu.jcu.assessment.studyflow.domain.model.QuizLoadFailure
import au.edu.jcu.assessment.studyflow.domain.model.QuizLoadResult
import au.edu.jcu.assessment.studyflow.domain.model.RevisionCard
import au.edu.jcu.assessment.studyflow.domain.model.RevisionCardWithQuestion
import au.edu.jcu.assessment.studyflow.domain.model.RevisionStatus
import au.edu.jcu.assessment.studyflow.domain.model.RevisionSummary
import au.edu.jcu.assessment.studyflow.domain.model.SubjectAccuracy
import au.edu.jcu.assessment.studyflow.domain.model.ThemeMode
import au.edu.jcu.assessment.studyflow.domain.model.UserSettings
import au.edu.jcu.assessment.studyflow.fakes.FakeAppContainer
import au.edu.jcu.assessment.studyflow.fakes.TestData
import au.edu.jcu.assessment.studyflow.fakes.emptyStatistics
import au.edu.jcu.assessment.studyflow.ui.components.TestTags
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.ZoneId

/**
 * End-to-end UI tests of the real navigation graph and screens, driven by FAKE repositories
 * (no database, no internet), so every run is deterministic.
 * Run with an emulator or device: ./gradlew connectedDebugAndroidTest
 */
@RunWith(AndroidJUnit4::class)
class StudyFlowAppTest {

    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private lateinit var container: FakeAppContainer
    private val q = TestData.threeQuestions

    private fun launch(configure: FakeAppContainer.() -> Unit = {}) {
        container = FakeAppContainer().apply(configure)
        rule.setContent { StudyFlowApp(container) }
        waitForTag(TestTags.HOME_SCREEN)
    }

    private fun waitForTag(tag: String, timeoutMs: Long = 5_000) {
        rule.waitUntil(timeoutMs) { rule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun waitForText(text: String, substring: Boolean = false, timeoutMs: Long = 5_000) {
        rule.waitUntil(timeoutMs) { rule.onAllNodesWithText(text, substring = substring).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun waitUntilGone(text: String, substring: Boolean = false, timeoutMs: Long = 5_000) {
        rule.waitUntil(timeoutMs) { rule.onAllNodesWithText(text, substring = substring).fetchSemanticsNodes().isEmpty() }
    }

    private fun back() = rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }

    private fun clickTag(tag: String) {
        rule.onNodeWithTag(tag).performScrollTo().performClick()
    }

    private fun clickText(text: String) {
        rule.onNodeWithText(text).performScrollTo().performClick()
    }

    private fun openLearn() {
        clickTag("tab_Learn")
        waitForTag(TestTags.LEARN_SCREEN)
    }

    private fun startQuiz() {
        openLearn()
        clickTag(TestTags.START_QUIZ)
        waitForTag(TestTags.QUIZ_SCREEN)
        waitForTag(TestTags.QUESTION_TEXT)
    }

    private fun answer(text: String) = clickTag(TestTags.answerOption(text))

    private fun next() = clickTag(TestTags.NEXT_BUTTON)

    // ============================ Landing page + navigation ============================

    @Test fun homeShowsRealGoalProgressAndGreeting() {
        launch {
            settingsRepository.state.value = UserSettings(dailyGoal = 20)
            statisticsRepository.answeredToday.value = 12
        }
        rule.onNodeWithText("Good morning").assertExists() // fixed test clock: 10:00 in Singapore
        rule.onNodeWithText("12 of 20 questions").assertExists()
        rule.onNodeWithText("8 more to reach today's goal", substring = true).assertExists()
        rule.onNodeWithText("Small steps count.").assertExists() // daily message from the (fake) repository
        rule.onNodeWithText("Suggested for you").assertExists()
    }

    @Test fun reachingTheDailyGoalShowsAnEncouragingMessage() {
        launch {
            settingsRepository.state.value = UserSettings(dailyGoal = 10)
            statisticsRepository.answeredToday.value = 10
        }
        rule.onNodeWithText("You reached today's goal. Well done!").assertExists()
    }

    @Test fun homeShowsTheUpcomingExamFromTheCalendar() {
        launch {
            calendarRepository.nextExam.value = CalendarEvent(
                1, "Exam Period", LocalDate.of(2026, 12, 3), LocalDate.of(2026, 12, 5), CalendarEventType.EXAM, "TR3"
            )
        }
        rule.onNodeWithText("Exam Period (TR3)").assertExists()
        rule.onNodeWithText("Starts in 6 days").assertExists()
    }

    @Test fun homeWithoutExamsExplainsThereAreNone() {
        launch()
        rule.onNodeWithText("No upcoming exam periods in your calendar.").assertExists()
    }

    @Test fun navigatingFromHomeToLearnUsingTheBottomBar() {
        launch()
        rule.onNodeWithTag("tab_Home").assertExists()
        openLearn()
        rule.onNodeWithText("Choose a subject and level", substring = true).assertExists()
    }

    @Test fun startQuizShortcutOnHomeOpensLearn() {
        launch()
        clickTag(TestTags.START_QUIZ)
        waitForTag(TestTags.LEARN_SCREEN)
    }

    @Test fun shortcutsOpenRevisionTimerCalendarAndLofi() {
        launch()
        clickText("Smart Revision"); waitForTag(TestTags.REVISION_SCREEN)
        back()
        waitForTag(TestTags.HOME_SCREEN)

        clickText("Focus Timer"); waitForText("Study in focused blocks with short breaks")
        back()
        waitForTag(TestTags.HOME_SCREEN)

        clickText("Academic Calendar"); waitForText("JCU Singapore 2026")
        back()
        waitForTag(TestTags.HOME_SCREEN)

        clickText("Lofi Music"); waitForText("Optional background music for studying")
        rule.onNodeWithContentDescription("Play music").assertExists()
    }

    @Test fun theFocusTimerStartsAndPauses() {
        launch()
        clickText("Focus Timer")
        waitForText("Study in focused blocks with short breaks")
        rule.onNodeWithText("25:00").assertExists()
        clickText("Start")
        waitForText("Pause")
        clickText("Pause")
        waitForText("Start")
        clickText("Reset")
        rule.onNodeWithText("25:00").assertExists()
    }

    @Test fun tappingTheCurrentTabAgainDoesNotCreateADuplicateDestination() {
        launch()
        openLearn()
        clickTag("tab_Learn") // already on Learn: must not push a second Learn screen
        back()
        // If a duplicate Learn had been pushed, Back would show Learn again instead of Home.
        waitForTag(TestTags.HOME_SCREEN)
        assertTrue(rule.onAllNodesWithTag(TestTags.LEARN_SCREEN).fetchSemanticsNodes().isEmpty())
    }

    @Test fun eachTabCanBeOpenedAndBackReturnsToHome() {
        launch()
        clickTag("tab_Progress"); waitForTag(TestTags.PROGRESS_SCREEN)
        clickTag("tab_Settings"); waitForTag(TestTags.SETTINGS_SCREEN)
        clickTag("tab_Learn"); waitForTag(TestTags.LEARN_SCREEN)
        back()
        waitForTag(TestTags.HOME_SCREEN)
    }

    // ============================ Learn: selecting quiz preferences ============================

    @Test fun selectingSubjectDifficultyAndOverridingTheSuggestion() {
        launch()
        openLearn()
        // The Mathematics card becomes selected
        clickTag(TestTags.subject(19))
        rule.onNodeWithTag(TestTags.subject(19)).assertIsSelected()
        // The suggestion explains itself
        waitForText("Suggested level: Medium")
        // Choosing a different level is allowed and acknowledged
        clickTag(TestTags.difficulty("Hard"))
        waitForText("You chose Hard.", substring = true)
        // ... and can be undone
        clickText("Use suggested level")
        waitUntilGone("You chose", substring = true)
    }

    @Test fun aFixedDefaultDifficultyInSettingsIsAppliedAndComparedWithTheSuggestion() {
        launch { settingsRepository.state.value = UserSettings(defaultDifficulty = DefaultDifficulty.EASY) }
        openLearn()
        waitForText("You chose Easy.", substring = true)
    }

    @Test fun offlinePracticeIsBlockedUntilEnoughQuestionsAreSaved() {
        launch { quizRepository.savedQuestionCount = 1 }
        openLearn()
        rule.onNodeWithText("Practise saved questions (offline)").performScrollTo().performClick()
        waitForText("At least 3 saved questions are needed", substring = true)
        rule.onNodeWithTag(TestTags.START_QUIZ).performScrollTo().assertIsNotEnabled()
    }

    // ============================ Quiz: answering ============================

    @Test fun theQuizShowsTheQuestionProgressAndWhereQuestionsCameFrom() {
        launch()
        startQuiz()
        rule.onNodeWithTag(TestTags.QUESTION_TEXT).assertTextEquals("What does CPU stand for?")
        rule.onNodeWithText("Question 1 of 3").assertExists()
        rule.onNodeWithText("Online questions (Open Trivia DB)").assertExists()
        rule.onNodeWithTag("tab_Learn").assertDoesNotExist() // bottom bar is hidden during a quiz
    }

    @Test fun selectingTheCorrectAnswerShowsImmediateFeedbackAndCannotBeChanged() {
        launch()
        startQuiz()
        answer("Central Processing Unit")
        waitForTag(TestTags.FEEDBACK)
        rule.onNodeWithText("Correct! Well done.").assertExists()
        // A second tap on a wrong option is ignored: the answer is locked
        answer("Computer Personal Unit")
        rule.onNodeWithText("Correct! Well done.").assertExists()
        rule.onNodeWithText("Not quite", substring = true).assertDoesNotExist()
        rule.onNodeWithTag(TestTags.NEXT_BUTTON).assertExists()
    }

    @Test fun aWrongAnswerExplainsTheCorrectOneInASupportiveWay() {
        launch()
        startQuiz()
        answer("Computer Personal Unit")
        waitForTag(TestTags.FEEDBACK)
        rule.onNodeWithText("Not quite - mistakes help us learn.").assertExists()
        rule.onNodeWithText("The correct answer is: Central Processing Unit").assertExists()
        rule.onNodeWithText("This question will be added to Smart Revision.").assertExists()
    }

    @Test fun savedQuestionsAreLabelledAndExplained() {
        launch {
            quizRepository.loadResult = QuizLoadResult.Success(
                q, au.edu.jcu.assessment.studyflow.domain.model.QuestionSource.SAVED, "You appear to be offline, so these are questions saved on this device."
            )
        }
        startQuiz()
        rule.onNodeWithText("Saved questions from this device").assertExists()
        rule.onNodeWithText("You appear to be offline", substring = true).assertExists()
    }

    // ============================ Quiz: completing and results ============================

    @Test fun completingAQuizShowsScoreAccuracyTimeAndMistakes() {
        launch()
        startQuiz()
        answer("Central Processing Unit"); next()   // correct
        answer("Swift"); next()                     // wrong
        answer("100"); next()                       // correct -> finishes

        waitForTag(TestTags.RESULTS_SCREEN)
        rule.onNodeWithText("2 / 3").assertExists()
        rule.onNodeWithContentDescription("Accuracy: 67 percent").assertExists()
        rule.onNodeWithText("00:00").assertExists() // the fake clock never moves
        rule.onNodeWithText("Review your mistakes").assertExists()
        rule.onNodeWithText("Which language runs on the JVM?").assertExists()
        rule.onNodeWithText("Your answer: Swift").assertExists()
        rule.onNodeWithText("Correct answer: Kotlin").assertExists()
        rule.onNodeWithText("1 question was added to Smart Revision", substring = true).assertExists()

        // Exactly one session was saved, with the right answers.
        assertEquals(1, container.quizRepository.saved.size)
        assertEquals(listOf(true, false, true), container.quizRepository.saved.single().answers.map { it.isCorrect })
    }

    @Test fun aPerfectQuizHasNoMistakesToReview() {
        launch()
        startQuiz()
        answer("Central Processing Unit"); next()
        answer("Kotlin"); next()
        answer("100"); next()
        waitForTag(TestTags.RESULTS_SCREEN)
        rule.onNodeWithText("3 / 3").assertExists()
        rule.onNodeWithText("No mistakes this time", substring = true).assertExists()
        rule.onNodeWithText("Review your mistakes").assertDoesNotExist()
    }

    @Test fun retryStartsAFreshQuizAndBackToHomeReturnsHome() {
        launch()
        startQuiz()
        repeat(3) { index ->
            answer(listOf("Central Processing Unit", "Kotlin", "100")[index]); next()
        }
        waitForTag(TestTags.RESULTS_SCREEN)

        clickText("Retry quiz")
        waitForTag(TestTags.QUIZ_SCREEN)
        waitForTag(TestTags.QUESTION_TEXT)
        assertEquals(2, container.quizRepository.loadCalls)
        rule.onNodeWithText("Question 1 of 3").assertExists()
    }

    @Test fun backToHomeFromResults() {
        launch()
        startQuiz()
        repeat(3) { index -> answer(listOf("Central Processing Unit", "Kotlin", "100")[index]); next() }
        waitForTag(TestTags.RESULTS_SCREEN)
        clickText("Back to Home")
        waitForTag(TestTags.HOME_SCREEN)
    }

    @Test fun aFailedSaveOffersRetryInsteadOfLosingTheQuiz() {
        launch { quizRepository.saveFails = true }
        startQuiz()
        repeat(3) { index -> answer(listOf("Central Processing Unit", "Kotlin", "100")[index]); next() }
        waitForTag(TestTags.ERROR_STATE)
        rule.onNodeWithText("could not be saved", substring = true).assertExists()

        container.quizRepository.saveFails = false
        clickText("Try again")
        waitForTag(TestTags.RESULTS_SCREEN)
        assertEquals(1, container.quizRepository.saved.size)
    }

    // ============================ Abandoning a quiz ============================

    @Test fun leavingAnActiveQuizAsksForConfirmation() {
        launch()
        startQuiz()
        answer("Central Processing Unit")

        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        rule.onNodeWithText("Leave this quiz?").assertIsDisplayed()

        // "Keep going" stays in the quiz
        rule.onNodeWithText("Keep going").performClick()
        rule.onNodeWithText("Leave this quiz?").assertDoesNotExist()
        rule.onNodeWithTag(TestTags.QUIZ_SCREEN).assertExists()

        // The close icon asks too; confirming returns to Learn and saves nothing
        rule.onNodeWithContentDescription("Exit quiz").performClick()
        rule.onNodeWithText("Leave this quiz?").assertIsDisplayed()
        rule.onNodeWithText("Leave quiz").performClick()
        waitForTag(TestTags.LEARN_SCREEN)
        assertTrue(container.quizRepository.saved.isEmpty())
    }

    // ============================ Statistics ============================

    @Test fun theProgressScreenShowsStatisticsFromTheRepository() {
        val zone = ZoneId.of("Asia/Singapore")
        launch {
            statisticsRepository.statistics = emptyStatistics().copy(
                completedQuizzes = 3, totalAnswered = 20, correctAnswers = 17, incorrectAnswers = 3,
                accuracyPercent = 85, averageScorePercent = 82, studySeconds = 3_900,
                weeklyActivity = StatisticsCalculator.lastSevenDays(emptyList(), LocalDate.of(2026, 11, 27), zone),
                subjects = listOf(SubjectAccuracy(18, "Information Technology", 10, 9), SubjectAccuracy(19, "Mathematics", 10, 5)),
                strongestSubject = SubjectAccuracy(18, "Information Technology", 10, 9),
                weakestSubject = SubjectAccuracy(19, "Mathematics", 10, 5),
                flashcardsReviewed = 6, flashcardsMastered = 2
            )
        }
        clickTag("tab_Progress")
        waitForTag(TestTags.PROGRESS_SCREEN)
        waitForText("Weekly activity")
        rule.onNodeWithContentDescription("Overall accuracy: 85 percent").assertExists()
        rule.onNodeWithContentDescription("Average quiz score: 82 percent").assertExists()
        rule.onNodeWithContentDescription("Quizzes completed: 3").assertExists()
        rule.onNodeWithContentDescription("Study time: 1 h 05 min").assertExists()
        rule.onNodeWithContentDescription("Information Technology: 90 percent correct, 9 of 10 answers").assertExists()
        rule.onNodeWithText("Strongest subject").assertExists()
        rule.onNodeWithText("Needs more practice").assertExists()
        rule.onNodeWithText("No questions answered in the last 7 days.").assertExists()
        // Filters are available
        // The period filters can be switched without losing the data
        clickTag("period_ALL")
        rule.onNodeWithContentDescription("Overall accuracy: 85 percent").assertExists()
        clickTag("period_MONTH")
        rule.onNodeWithContentDescription("Overall accuracy: 85 percent").assertExists()
    }

    // ============================ Settings ============================

    @Test fun changingSettingsUpdatesThePersistedPreferences() {
        launch()
        clickTag("tab_Settings")
        waitForTag(TestTags.SETTINGS_SCREEN)

        clickTag("theme_DARK")
        rule.waitUntil(3_000) { container.settingsRepository.state.value.themeMode == ThemeMode.DARK }

        clickTag("difficulty_default_HARD")
        rule.waitUntil(3_000) { container.settingsRepository.state.value.defaultDifficulty == DefaultDifficulty.HARD }

        clickTag("toggle_timer")
        rule.waitUntil(3_000) { !container.settingsRepository.state.value.showQuizTimer }
    }

    @Test fun privacyInformationIsShownInSettings() {
        launch()
        clickTag("tab_Settings")
        waitForTag(TestTags.SETTINGS_SCREEN)
        rule.onNodeWithText("What StudyFlow stores").performScrollTo().assertExists()
        rule.onNodeWithText("What goes over the internet").assertExists()
        rule.onNodeWithText("No account, no ads", substring = true).assertExists()
        rule.onNodeWithText("How StudyFlow suggests difficulty").assertExists()
    }

    @Test fun deletingLearningHistoryNeedsConfirmation() {
        launch()
        clickTag("tab_Settings")
        waitForTag(TestTags.SETTINGS_SCREEN)

        clickTag("delete_history")
        rule.onNodeWithText("Delete learning history?").assertIsDisplayed()
        rule.onNodeWithText("Cancel").performClick()
        assertEquals("cancelling deletes nothing", 0, container.learningHistoryRepository.deleteCalls)

        clickTag("delete_history")
        rule.onNodeWithTag("confirm_delete").performClick()
        rule.waitUntil(3_000) { container.learningHistoryRepository.deleteCalls == 1 }
        waitForText("Your learning history was deleted from this device.")
    }

    // ============================ Empty and error states ============================

    @Test fun progressWithNoHistoryShowsAFriendlyEmptyState() {
        launch()
        clickTag("tab_Progress")
        waitForTag(TestTags.PROGRESS_SCREEN)
        waitForTag(TestTags.EMPTY_STATE)
        rule.onNodeWithText("No learning history yet").assertExists()
        clickText("Start learning")
        waitForTag(TestTags.LEARN_SCREEN)
    }

    @Test fun revisionWithNoCardsExplainsHowCardsAreCreated() {
        launch()
        clickText("Smart Revision")
        waitForTag(TestTags.REVISION_SCREEN)
        waitForTag(TestTags.EMPTY_STATE)
        rule.onNodeWithText("No flashcards yet").assertExists()
        rule.onNodeWithText("answer a quiz question incorrectly", substring = true).assertExists()
    }

    @Test fun revisionCardsAreRevealedAndReviewed() {
        val card = RevisionCardWithQuestion(
            RevisionCard(5, q[0].id, 1, LocalDate.of(2026, 11, 27), RevisionStatus.LEARNING, 0, null), q[0]
        )
        launch {
            revisionRepository.due.value = listOf(card)
            revisionRepository.summary.value = RevisionSummary(dueToday = 1, reviewedToday = 0, totalCards = 1, masteredCards = 0)
        }
        clickText("Smart Revision")
        waitForTag(TestTags.FLASHCARD)
        rule.onNodeWithText("Due today").assertExists()
        rule.onNodeWithContentDescription("Double tap to reveal the answer", substring = true).assertExists()
        rule.onNodeWithText("I Know This").assertDoesNotExist() // answer still hidden

        clickTag(TestTags.FLASHCARD)
        rule.onNodeWithContentDescription("Answer: Central Processing Unit", substring = true).assertExists()
        rule.onNodeWithText("Review Again").assertExists()
        clickText("I Know This")
        rule.waitUntil(3_000) { container.revisionRepository.reviews == listOf(5L to true) }
    }

    @Test fun aQuizLoadFailureShowsTheMessageAndCanBeRetried() {
        launch {
            quizRepository.loadResult = QuizLoadResult.Failure(
                QuizLoadFailure.NO_CONNECTION_AND_NO_SAVED, "No internet connection, and there are not enough saved questions for this choice yet."
            )
        }
        openLearn()
        clickTag(TestTags.START_QUIZ)
        waitForTag(TestTags.ERROR_STATE)
        rule.onNodeWithText("No internet connection", substring = true).assertExists()

        clickText("Try again")
        rule.waitUntil(3_000) { container.quizRepository.loadCalls == 2 }

        clickText("Back")
        waitForTag(TestTags.LEARN_SCREEN)
    }

    @Test fun historyWithNoQuizzesShowsAnEmptyState() {
        launch()
        openLearn()
        clickText("Quiz History")
        waitForText("No quizzes yet")
        waitForTag(TestTags.EMPTY_STATE)
    }
}
