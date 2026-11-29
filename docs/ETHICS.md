# StudyFlow – Ethical Design Log

Each row records an ethical issue, the technical decision made, where it lives in the code, and how to verify it. 

**ACS mapping:** the last column is deliberately left for you to complete using the issues from your **Assessment 2 presentation** (not provided yet, so none are invented here). Use the exact wording of the ACS Code of Professional Conduct / Code of Ethics when you fill it in; check the official text rather than relying on this file.

| # | Issue | Decision and reason | Code / how to verify | ACS value (complete from Assessment 2) |
|---|---|---|---|---|
| 1 | **Privacy / data minimisation** | Everything is stored on the device. No account, analytics, ads or tracking. The only permission is `INTERNET` (no location, camera, microphone, contacts). | `AndroidManifest.xml`; Settings → Privacy | |
| 2 | **Accurate privacy information** | The privacy text describes what is stored, what goes over the internet (and to which hosts), and what is not done. It was written from the real behaviour (see "Privacy claims check" below). | `SettingsScreen.kt` | |
| 3 | **Backup behaviour** | `allowBackup="false"` and both rule files exclude all data, so quiz history cannot leave the device through Android cloud backup or device transfer. Stated in the privacy text. | `AndroidManifest.xml`, `res/xml/backup_rules.xml`, `data_extraction_rules.xml` | |
| 4 | **User control of data** | "Delete learning history" with a confirmation dialog that lists exactly what is deleted and kept; deletion is one transaction (all or nothing). | `LearningHistoryDao`, `SettingsScreen`; test `deletingHistoryRemovesLearningDataButKeepsSavedQuestions` | |
| 5 | **Transparency of the algorithm** | Recommendations are rule-based, shown with a plain-language reason, and the rules are documented in Settings. No AI service; the README says so (no overclaiming "AI"). | `DifficultyRecommender`, `LearnScreen`, `HomeScreen`, Settings | |
| 6 | **Autonomy** | Every recommended level can be overridden; the default can be fixed in Settings; the student is told that their choice is fine. | `LearnViewModel`, `LearnScreen`; UI test `selectingSubjectDifficultyAndOverridingTheSuggestion` | |
| 7 | **Fairness / no assumptions about ability** | Rules use only recent answers, require a minimum amount of data, start from a neutral Medium, and avoid ability language (tested: the text never says "smart", "weak student"…). Accuracy is rounded *down* so a student is never pushed to Hard by rounding. | `DifficultyRecommenderTest` | |
| 8 | **Non-manipulative design** | No streaks, no loss-aversion messages, no guilt notifications (there are no notifications at all). Goals are "a guide, not a rule"; messages are supportive for every score. | `HomeScreen`, `ResultsScreen`, Settings | |
| 9 | **Wellbeing** | Quiz timer can be hidden; no countdowns; the focus timer encourages breaks. | `UserSettings.showQuizTimer`, `TimerScreen` | |
| 10 | **Accessibility** | Contrast measured (≥4.5:1), 48 dp targets, font scaling, TalkBack descriptions, chart text summaries, colour never the only signal. | `docs/UI_UX_DESIGN.md` | |
| 11 | **Content integrity and licensing** | Quiz content is CC BY-SA 4.0 (Open Trivia DB) and is credited in Settings; Open Trivia questions are labelled as general practice, not authoritative course content. Lofi tracks show artist + licence link. | Settings → About; `LofiScreen` | |
| 12 | **Respect for services** | The 5-second API limit is obeyed in code; questions are cached to reduce requests. | `QuizRemoteDataSource`; test `requestsAreSpacedAtLeast5SecondsApart` | |
| 13 | **Honesty about "Lofi generation"** | The feature streams existing licensed tracks and says so; AI music generation would need keys, cost and sending prompts to third parties. | `LofiRepositoryImpl`, `LofiScreen` | |
| 14 | **Secrets** | The Jamendo client id is read from git-ignored `local.properties`, never committed. | `app/build.gradle.kts`, `.gitignore` | |
| 15 | **Professional responsibility** | Failures are explained in plain language with a way forward (retry / back); a failed save never silently loses a quiz. | `QuizViewModel` (`SAVE_ERROR`); UI test `aFailedSaveOffersRetryInsteadOfLosingTheQuiz` | |

## Privacy claims check (keep this true when you change the app)

| Claim in the app | Where it is true |
|---|---|
| "Only permission is Internet" | `AndroidManifest.xml` has a single `<uses-permission>` |
| "Data is excluded from Android cloud backup and device transfer" | `allowBackup=false` + `dataExtractionRules` + `fullBackupContent` exclude all domains |
| "Quiz questions come from opentdb.com; it receives subject, level, number and your IP" | `OpenTriviaApi.getQuestions(amount, category, difficulty, type)` |
| "Daily message from dummyjson.com" | `QuoteApi` (no parameters sent) |
| "Lofi loads from jamendo.com only when you open the Lofi screen" | `LofiViewModel.init` → `loadPlaylist()` (no request elsewhere) |
| "Results, answers and statistics are never uploaded" | No API accepts or sends learning data |

*Known gap to mention in your reflection:* the app depends on third-party services whose own privacy practices StudyFlow cannot control (they can see the device's IP address).
