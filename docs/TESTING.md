# StudyFlow – Testing Guide

> **Status when this was written: the tests have been WRITTEN but NOT EXECUTED.**
> The authoring environment had no Android SDK, Gradle or emulator, so nothing could be compiled or run.
> Do not submit "all tests pass" until you have run them yourself and filled in the results table at the bottom.

## 1. What exists

| Suite | Location | Runs on | Count | Needs |
|---|---|---|---|---|
| **Local (JVM) unit tests** | `app/src/test` | your computer | 102 | nothing |
| **Room database tests** | `app/src/androidTest/.../data/RoomDatabaseTest.kt` | emulator/device | 32 | emulator or phone |
| **Compose UI tests** | `app/src/androidTest/.../ui/StudyFlowAppTest.kt` | emulator/device | 32 | emulator or phone |
| Shared fakes + test data | `app/src/sharedTest` | both | – | – |

No test uses the live internet. The API is replaced by `MockWebServer` (JVM) or `FakeOpenTriviaApi`; the UI tests use `FakeAppContainer`.

## 2. Running the tests in Android Studio

1. **Sync Gradle** (File → Sync Project with Gradle Files). Fix any version message first (see section 6).
2. **JVM unit tests:** in the *Project* view right-click `app/src/test` → **Run 'Tests in …'**. Or: `./gradlew testDebugUnitTest`. Reports: `app/build/reports/tests/testDebugUnitTest/index.html`.
3. **Instrumented tests:** start an emulator (API 26+; API 34–36 recommended) or plug in a phone with USB debugging. Right-click `app/src/androidTest` → **Run 'Tests in …'**. Or: `./gradlew connectedDebugAndroidTest`. Reports: `app/build/reports/androidTests/connected/debug/index.html`.
4. To run one test: click the green ▶ beside the function. To rerun failures only: **Rerun Failed Tests** in the Run window.
5. Tip: disable device animations (Developer options → window/transition/animator scale = off) for steadier UI tests.

## 3. Requirement → test mapping

| Required check | Test(s) |
|---|---|
| Correct quiz score calculation | `QuizScorerTest`, `QuizViewModelTest.finishing saves every answer with the correct score and duration`, UI `completingAQuizShowsScoreAccuracyTimeAndMistakes` |
| Zero-question edge cases | `QuizScorerTest.zero questions…`, `StatisticsCalculatorTest.no history gives null percentages…`, `QuizViewModelTest.an empty question list is an error` |
| Adaptive difficulty thresholds | `DifficultyRecommenderTest` (49/50/79/80, floor rounding, window) |
| Insufficient learning history | `DifficultyRecommenderTest.no history…`, `nine answers is not enough and ten is enough` |
| Weakest subject identification | `DifficultyRecommenderTest` (weakest, ties), `StatisticsCalculatorTest.strongest and weakest…` |
| Spaced repetition intervals | `RevisionSchedulerTest` (1→3→7→14→mastered, reset, due) |
| Duplicate revision card prevention | `RevisionSchedulerTest.missing an existing question resets that same card…`, Room `missedQuestionsCreateOneFlashcardEvenWhenMissedAgain` |
| Learning statistics calculations | `StatisticsCalculatorTest`, Room `overallAccuracySubjectAccuracyAndAverageScore…`, `periodFilters…`, `weeklyActivity…` |
| API failure handling | `QuizRemoteDataSourceTest` (code 1, 5, 2, HTTP 429/500, bad JSON, empty body, offline, rate-limit wait), Room offline/rate-limit/insufficient-cache tests |
| Room: saving sessions | `savingAQuizStoresTheSessionAndEveryAnswer`, `aFailureInTheMiddleOfSavingRollsEverythingBack` |
| Room: retrieving answer records | `answerRecordsKeepTheSelectedAnswerAndCorrectness` |
| Room: statistics | the statistics tests above |
| Room: revision cards | `reviewingMovesTheCardAlongTheSchedule`, `onlyDueLearningCardsAreReturned`, `masteredCardComesBackWhenMissedAgain` |
| Room: deleting history | `deletingHistoryRemovesLearningDataButKeepsSavedQuestions` |
| UI: Home → Learn | `navigatingFromHomeToLearnUsingTheBottomBar`, `startQuizShortcutOnHomeOpensLearn` |
| UI: selecting quiz preferences | `selectingSubjectDifficultyAndOverridingTheSuggestion`, `offlinePracticeIsBlocked…` |
| UI: selecting and submitting an answer | `selectingTheCorrectAnswerShowsImmediateFeedbackAndCannotBeChanged`, `aWrongAnswerExplains…` |
| UI: completing a quiz / results | `completingAQuizShowsScoreAccuracyTimeAndMistakes`, `aPerfectQuiz…`, `retryStarts…` |
| UI: statistics screen | `theProgressScreenShowsStatisticsFromTheRepository` |
| UI: updating settings | `changingSettingsUpdatesThePersistedPreferences`, `deletingLearningHistoryNeedsConfirmation` |
| UI: empty and error states | `progressWithNoHistory…`, `revisionWithNoCards…`, `aQuizLoadFailureShowsTheMessageAndCanBeRetried`, `historyWithNoQuizzes…`, `aFailedSaveOffersRetry…` |
| UI: abandon confirmation | `leavingAnActiveQuizAsksForConfirmation` |

## 4. Manual verification (things automated tests cannot prove)

### 4.1 Persistence after restarting the app
1. Install and open StudyFlow. **Settings** → set Theme = Dark, Daily goal = 30, Default difficulty = Hard.
2. **Learn** → Computer Science → Easy → 5 questions → finish a quiz, deliberately getting 2 wrong.
3. Open **Focus Timer**, choose 15 minutes, let a session finish (or temporarily pick the shortest option).
4. Note on **Progress**: quizzes completed, accuracy, study time. On **Smart Revision** note the due cards.
5. **Kill the app** (recent apps → swipe away) *and* reopen it; optionally also restart the device.
6. Check: theme is still dark; Settings shows 30 / Hard; Progress shows the same numbers; the quiz appears in **Quiz History** and reopens with its mistakes; the flashcards are still there; the calendar still shows an exam card on Home.
7. Optional inspection: **View → Tool Windows → App Inspection → Database Inspector**, open `studyflow.db`, browse `quiz_sessions`, `answer_records`, `revision_cards`, `study_sessions`.

### 4.2 Offline learning
1. With internet, play one Computer Science / Easy quiz (this caches questions).
2. Turn on flight mode. Start the same subject and level again → the quiz should open with the badge **"Saved questions from this device"** and an explanation banner.
3. Choose a subject/level you have never played while offline → a clear message explains that saved questions are needed.
4. Open **Smart Revision** while offline → cards still work.
5. Learn → switch **Practise saved questions** on → no network request is made.

### 4.3 Rate limit and failures
- Finish a quiz and immediately start another online: the loading message may last up to ~5 seconds (the API limit) – it should not show an error.
- Turn on flight mode during loading → fallback to saved questions or a clear error.

### 4.4 Delete learning history
Settings → Delete learning history → Cancel (nothing changes) → Delete → Confirm. Progress shows the empty state; History and flashcards are empty; Settings values and saved practice questions remain.

### 4.5 TalkBack script (≈10 minutes)
Enable TalkBack, then: swipe through Home (each KPI/card reads as one phrase) · Learn (subjects read as radio buttons "selected / not selected") · answer a question (feedback is announced; the correct option announces "Correct answer") · Progress (chart is read as one sentence) · Settings (toggles announce on/off) · flip a flashcard ("Double tap to reveal the answer").
Also test **Settings → Display size and text → Font size = Largest**: nothing should be cut off or overlap.

## 5. Results log (fill in after you run)

| Date | Suite | Command / method | Passed | Failed | Notes |
|---|---|---|---|---|---|
| | JVM unit | `./gradlew testDebugUnitTest` | | | |
| | Room | `connectedDebugAndroidTest` | | | |
| | Compose UI | `connectedDebugAndroidTest` | | | |
| | Manual 4.1 persistence | | | | |
| | Manual 4.2 offline | | | | |
| | Manual 4.5 TalkBack | | | | |

## 6. Troubleshooting

| Symptom | Likely fix |
|---|---|
| Sync error "requires compileSdk 37" | A library is newer than allowed. Keep the versions in `gradle/libs.versions.toml` (they were chosen for compileSdk 36) or raise `compileSdk` and install that SDK. |
| KSP / Room: "kotlin metadata" or processor version error | Align `ksp` in `libs.versions.toml` with `kotlin` (format `<kotlin>-<ksp>`); Android Studio's "Upgrade" quick-fix shows the matching pair. |
| `Unresolved reference: BuildConfig` | Sync Gradle; `buildFeatures { buildConfig = true }` is already set. |
| Compose UI tests: "No compose hierarchies found" | `ui-test-manifest` must be a `debugImplementation` dependency (it is); run on a device with API 26+. |
| UI test cannot find a node | Raise `waitUntil` timeouts, disable animations, check the `TestTags` object. |
| `FakeOpenTriviaApi` signature error | `OpenTriviaApi.getQuestions` parameters changed – update the override. |
