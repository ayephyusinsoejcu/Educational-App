# StudyFlow – Adaptive Learning & Smart Revision App

CP3406 Assessment 3 (Education App). StudyFlow helps university students practise with quizzes, revise mistakes with spaced-repetition flashcards, and see their progress – while staying in control of their data.
It grew from the Assessment 1 utility app (focus timer + academic calendar), which are kept as supporting features.

## Features

| Area | What it does |
|---|---|
| **Home** | Daily goal progress, personalised subject/difficulty suggestion *with the reason*, quick actions, next exam from the academic calendar, daily message |
| **Learn → Quiz** | 5 subjects (Open Trivia DB categories), Easy/Medium/Hard, 5–20 questions, randomised options, immediate feedback, optional timer, online or saved (offline) questions |
| **Quiz Results** | Score, accuracy, time, review of mistakes, retry |
| **Smart Revision** | Flashcards created automatically from wrong answers; review schedule 1 → 3 → 7 → 14 days; works offline |
| **Progress** | Weekly / monthly / all-time statistics, weekly activity chart, subject accuracy, strongest/weakest subject, recent quizzes |
| **Settings** | Theme, default difficulty, quiz length, daily goal, quiz timer, focus lengths, privacy information, delete learning history |
| **Focus Timer** *(from Assessment 1)* | Focus/break countdown; completed sessions count as study time |
| **Academic Calendar** *(from Assessment 1)* | JCU Singapore 2026 trimesters, now stored as real dates in Room |
| **Lofi Music** | Optional Creative Commons lofi streaming (needs a free Jamendo client id) |

**Adaptive = transparent rules, not AI.** Below 50% recent accuracy → Easy; 50% to under 80% → Medium; 80%+ → Hard; needs ≥10 recent answers (≥5 per subject). No external AI service is used and no learning data leaves the device.

## Tech stack

Kotlin 2.2.10 · Jetpack Compose + Material 3 (BOM 2024.09.00) · Navigation Compose 2.8.9 (type-safe routes) · ViewModel + StateFlow + Coroutines · Room 2.8.5 (KSP) · Preferences DataStore 1.1.7 · Retrofit 2.11 + Gson · manual dependency injection · JUnit 4, MockWebServer, coroutines-test, Compose UI Test.
Build: AGP 9.4.1, Gradle 9.6.0, minSdk 26, compileSdk/targetSdk 36.

## Architecture

Presentation (Compose + ViewModels) → Domain (models, repository interfaces, business rules) → Data (Room, Retrofit, DataStore). See **[docs/ARCHITECTURE.md](docs/ARCHITECTURE.md)** for the diagram, ER diagram and the reason behind each decision.

Other documents: [UI/UX design](docs/UI_UX_DESIGN.md) · [Ethics log](docs/ETHICS.md) · [Testing guide](docs/TESTING.md)

## Getting started

1. Open the project in a current Android Studio and let Gradle sync.
2. Run the `app` configuration on an emulator/phone (API 26+).
3. *(Optional, Lofi music only)* register a free app at <https://developer.jamendo.com>, then add to `local.properties` (this file is git-ignored):
   ```
   JAMENDO_CLIENT_ID=your_client_id
   ```
   Without it the Lofi screen explains how to set it up; the rest of the app is unaffected. Check the JSON fields in `JamendoTrackDto` against the live response the first time you run it.

## Tests

```
./gradlew testDebugUnitTest            # JVM tests (no device)
./gradlew connectedDebugAndroidTest    # Room + Compose UI tests (emulator/device)
```
Full instructions, the requirement→test mapping and manual checks: **[docs/TESTING.md](docs/TESTING.md)**. *Record your real results there; do not claim a pass you have not seen.*

## Data sources and licences

| Source | Used for | Terms |
|---|---|---|
| [Open Trivia DB](https://opentdb.com/api_config.php) | Quiz questions | CC BY-SA 4.0 – attribution shown in Settings; limit 1 request per IP per 5 s (obeyed in code) |
| [DummyJSON](https://dummyjson.com/) | Daily message (offline fallback built in) | Public test API |
| [Jamendo](https://developer.jamendo.com) | Lofi tracks | Creative Commons per track; artist + licence link shown in the player; free key for non-commercial use |

## Privacy summary

On-device storage only; one permission (`INTERNET`); no accounts, ads or analytics; excluded from Android backup/transfer; "Delete learning history" in Settings. Details and the checks that keep these claims true: [docs/ETHICS.md](docs/ETHICS.md).

## Migrating from the Assessment 1 project

The package is renamed from `au.edu.jcu.assessment.utilityapp` to `au.edu.jcu.assessment.studyflow`, so **copy the files, don't merge them**:
1. In your repo create a branch `assessment-3`.
2. Delete the old `app/src/main/java/.../utilityapp` folder and old tests.
3. Copy this project's `app/`, `gradle/libs.versions.toml`, `build.gradle.kts`, `settings.gradle.kts`, `docs/`, `README.md`, `.gitignore` over your repo.
4. Untrack IDE files already committed: `git rm -r --cached .idea` (the new `.gitignore` ignores them).
5. Sync, run, commit in small steps with meaningful messages.

What happened to the Assessment 1 parts: the focus timer logic is kept (monotonic-clock deadline) but now persisted/connected; the calendar data was converted from text to real dates; the quote API is kept as the daily message with an offline fallback; the in-app "Exit App" dialog was removed (Android apps should not close themselves; Back/Home do that); dark mode is now a 3-way theme setting saved in DataStore.

## Known issues and limitations

- **Calendar data check:** the Assessment 1 data says TR3 results are "Wed 18 Dec 2026", but 18 Dec 2026 is a **Friday**. The date `18` was kept; verify against JCU's official calendar and fix `CalendarSeed.kt`/`JcuTrimesters.kt`.
- Open Trivia DB is general trivia (community-written), not course content; the app labels it as practice.
- The calendar covers 2026 only; update `CalendarSeed.kt` for 2027 (or add a calendar editor).
- Compose BOM 2024.09.00 / Navigation 2.8.9 are intentionally the generation compatible with `compileSdk 36`; newer Navigation (2.10+) requires compileSdk 37.
- Strings are written in code; moving them to `strings.xml` would be needed for localisation.
- Music pauses when the app is backgrounded (no background service).
- Not yet verified on a physical device with TalkBack.

## Academic Context

**Institution:** James Cook University Singapore

**Subject:** CP3406 / CP5307 – Mobile Computing

**Assessment:** Assessment 3 – Educational App

**Application:** StudyFlow - Adaptive Learning & Smart Revision App

**Development Language:** Kotlin

**Development Environment:** Android Studio

**UI Framework:** Jetpack Compose with Material Design 3

---

## 📚 License

StudyFlow was developed for educational purposes as part of **CP3406 / CP5307 Assessment 3: Educational App** at James Cook University Singapore.

The project demonstrates the practical application of Android development principles, user interface design, reactive state management, MVVM-inspired architecture, and REST API integration.

Any third-party libraries, frameworks, and external services remain subject to their respective licences and terms of use.
