# StudyFlow – Architecture Guide

Written for a university IT student: every decision says **what** it is and **why**.

## 1. The three layers

```
 ┌──────────────────────────────────────────────────────────────┐
 │ PRESENTATION  (ui/)                                           │
 │  Compose screens  ⇄  ViewModels (StateFlow<UiState>)          │
 ├──────────────────────────────────────────────────────────────┤
 │ DOMAIN  (domain/)   pure Kotlin – no Android imports          │
 │  models · repository INTERFACES · business logic              │
 │  (DifficultyRecommender, RevisionScheduler, QuizScorer,       │
 │   StatisticsCalculator, HtmlEntityDecoder)                    │
 ├──────────────────────────────────────────────────────────────┤
 │ DATA  (data/)                                                 │
 │  Room (entities, DAOs, converters) · Retrofit (APIs, DTOs) ·  │
 │  DataStore · repository IMPLEMENTATIONS · MediaPlayer wrapper │
 └──────────────────────────────────────────────────────────────┘
        di/AppContainer wires the layers together
```

**Dependency rule:** arrows point *down* only. The UI knows the domain; the data layer implements domain interfaces; the domain knows nothing about Room, Retrofit or Compose.
**Why:** the important rules (scoring, recommendations, spaced repetition, statistics) live in plain Kotlin classes that are tested in milliseconds on a laptop, and the UI can be tested with fake repositories.

## 2. Packages

| Package | Contents |
|---|---|
| `ui/home, learn, quiz, results, revision, progress, settings, timer, calendar, history, lofi` | One folder per feature: `XxxScreen.kt` (Compose) + `XxxViewModel.kt` |
| `ui/components` | Reusable pieces (`StudyCard`, `KpiCard`, `ScreenColumn`, `EmptyState`, `ErrorState`…) |
| `ui/navigation` | Type-safe routes, navigation helpers |
| `ui/theme` | Lavender colour scheme, typography, feedback colours |
| `domain/model` | `Question`, `QuizSessionSummary`, `RevisionCard`, `UserSettings`… |
| `domain/repository` | Interfaces: `QuizRepository`, `RevisionRepository`, `StatisticsRepository`… |
| `domain/logic` | Business rules (see below) |
| `data/local` | `StudyFlowDatabase`, `entity/`, `dao/`, `model/` (query result rows), `Converters`, `CalendarSeed` |
| `data/remote` | `OpenTriviaApi`, `QuoteApi`, `JamendoApi`, `dto/`, `QuizRemoteDataSource`, mappers |
| `data/repository` | `QuizRepositoryImpl` and the other implementations |
| `data/prefs` | `UserPreferencesRepository` (DataStore) |
| `data/audio` | `AndroidLofiPlayerController` (MediaPlayer) |
| `di` | `AppContainer` (interface) + `DefaultAppContainer` |

## 3. Decisions and reasons

| Decision | Reason (plain language) |
|---|---|
| **MVVM with one `StateFlow<UiState>` per screen** | The screen is a function of its state: it just draws what the ViewModel says. State survives rotation because it lives in the ViewModel. One immutable object updated with `update {}` means two changes can never be half-applied. |
| **Repository interfaces in `domain`** | ViewModels ask for "a QuizRepository", not "Room + Retrofit". Tests pass a fake; the real thing can change without touching the UI. |
| **Manual dependency injection (`AppContainer`) instead of Hilt** | The brief allows "Hilt or a well-structured manual container". The project uses AGP 9.4.1 with KSP for Room, and Hilt adds a second annotation processor and version-compatibility risk. A hand-written container teaches the same idea (classes receive dependencies through their constructor), is easy to read, and is easy to replace with Hilt later. |
| **`AppContainer` is an *interface*** | UI tests build a `FakeAppContainer`, so the real navigation graph runs with no database and no internet. |
| **Business rules are classes with no Android code** | `DifficultyRecommender` etc. are deterministic functions of their input → trivially unit-testable, easy to explain in the reflection. |
| **Room is the single source of truth** | Screens read from the database (as Flows). When data changes (a quiz finishes, a card is reviewed), every screen updates automatically; nothing is copied around by hand. |
| **Score is *derived*, not stored** | A quiz's score is calculated from its answer records (`COUNT/SUM` in SQL). There is no second copy that could disagree. |
| **Question id = hash of content** | OpenTDB questions have no id. A stable id makes caching and flashcards duplicate-proof: the same question downloaded twice is the same row. |
| **One transaction when a quiz finishes** | Session + answers + flashcards are written together (`database.withTransaction`). If any step fails nothing is saved, so history and revision cards cannot be inconsistent. |
| **Unique index on `revision_cards.questionId`** | The database itself refuses duplicate flashcards; the scheduler also *resets* an existing card instead of creating another. |
| **Offline-first quiz loading** | Try the network → cache what arrives → if the network fails, use cached questions and say so in the UI. No `ACCESS_NETWORK_STATE` permission is needed: a failed request is the signal. |
| **`QuizRemoteDataSource` returns a sealed result** | Every outcome (success, no results, rate limited, offline, server error, bad JSON) is a value. The repository and UI handle each case explicitly; nothing is a surprise exception. |
| **5-second rate limiter inside the data source** | The API allows one request per IP every 5 seconds. A `Mutex` + monotonic clock makes callers wait instead of failing. |
| **`MonotonicClock` + `java.time.Clock` are injected** | Time is a dependency. Tests control it, so timers, durations and "today" are deterministic. |
| **Settings in Preferences DataStore** | Small key-value data, read as a Flow, updated atomically. Values are clamped on read so a corrupt file cannot crash the app. |
| **Type-safe navigation, only primitives as arguments** | Wrong argument types fail at compile time. Complex data (a finished quiz) is loaded from Room by id, so it survives process death. |
| **Timer ViewModel scoped to the Activity** | The timer keeps counting while you browse the app (same behaviour as Assessment 1). |
| **Music: `MediaPlayer`, no background service** | Fewer permissions and less complexity. Playback pauses when the app is backgrounded (a privacy-friendly choice). |

## 4. Business logic classes

| Class | Responsibility | Key rules |
|---|---|---|
| `QuizScorer` | Correctness + percentages | Exact string match; `percent(c, 0) = 0` (no divide by zero) |
| `DifficultyRecommender` | Suggest subject + level | <50% Easy · 50–<80% Medium · ≥80% Hard · ≥10 recent answers overall, ≥5 per subject · last 50 answers · accuracy rounded **down** · deterministic tie-breaks |
| `RevisionScheduler` | Spaced repetition | 1, 3, 7, 14 days · missed question → card due today, interval 1 · Review Again → tomorrow · I Know This → next step · at 14 → MASTERED |
| `StatisticsCalculator` | Progress numbers | accuracy = correct ÷ answered · null if nothing answered · average of per-quiz scores · 7-day buckets by *local* date |
| `HtmlEntityDecoder` | Clean API text | `&quot;`, `&#039;`, `&eacute;`… decoded once |

## 5. Database (Room, version 1)

```mermaid
erDiagram
    QUIZ_SESSIONS ||--o{ ANSWER_RECORDS : "has (CASCADE)"
    QUESTIONS ||--o{ ANSWER_RECORDS : "answered in (RESTRICT)"
    QUESTIONS ||--o| REVISION_CARDS : "has at most one (CASCADE, UNIQUE)"
    QUIZ_SESSIONS { long id PK; int categoryId; string categoryName; string difficulty; long completedAt; long durationSeconds }
    QUESTIONS { string id PK; string text; int categoryId; string difficulty; string correctAnswer; string incorrectAnswers_json; long cachedAt }
    ANSWER_RECORDS { long id PK; long quizSessionId FK; string questionId FK; string selectedAnswer; bool isCorrect }
    REVISION_CARDS { long id PK; string questionId FK_UNIQUE; int intervalDays; long nextReviewDate; string status; int timesReviewed; long lastReviewedOn }
    STUDY_SESSIONS { long id PK; long durationSeconds; long completedAt }
    CALENDAR_EVENTS { long id PK; string title; long startDate; long endDate; string type; string trimesterCode }
```

| Relationship | Behaviour | Why |
|---|---|---|
| Session → Answers | `CASCADE` | Deleting a session removes its answers |
| Question → Answers | `RESTRICT` | History can never lose the question it refers to |
| Question → Card | `CASCADE`, unique | One flashcard per question |
| Indices | `(categoryId, difficulty)`, `completedAt`, `(quizSessionId, questionId) UNIQUE`, `(status, nextReviewDate)`… | Fast cache lookups, history, due-card queries; unique pair prevents double-answering |
| Type converters | `Instant`↔epoch ms, `LocalDate`↔epoch day, `List<String>`↔JSON | Room stores only simple types; epoch values sort/compare correctly in SQL |

**Deleting history** (`LearningHistoryDao.deleteAllLearningHistory`, one `@Transaction`): cards → answers → sessions → study sessions. Cached questions, settings and the calendar are *not* personal learning data and remain.
**Cache cleanup** (`trimCache`): removes questions older than 90 days **unless** an answer or flashcard still refers to them.

## 6. Data flow examples

**Finishing a quiz:** `QuizScreen` → `QuizViewModel.next()` → `QuizRepository.saveCompletedQuiz()` → *transaction*: cache questions, insert session, insert answers, upsert flashcards (via `RevisionScheduler`) → returns session id → UI navigates to `QuizResultsRoute(id)` → `ResultsViewModel` loads it from Room.
**Home recommendation:** Room answer history → `RecommendationRepositoryImpl` → `DifficultyRecommender.recommend()` → `HomeViewModel` / `LearnViewModel` → screens (with the explanation text).
**Offline:** `loadQuestions()` → network fails → `QuestionFetchResult.NetworkError` → cached questions + notice "You appear to be offline…" → `QuizScreen` badge "Saved questions from this device".

## 7. Adding a feature (recipe)

1. Model + interface in `domain`. 2. Entity/DAO/implementation in `data`; register in `StudyFlowDatabase`/`AppContainer`. 3. ViewModel exposing `StateFlow`. 4. Screen + route. 5. Fake in `src/sharedTest` + tests.
