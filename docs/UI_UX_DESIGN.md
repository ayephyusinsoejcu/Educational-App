# StudyFlow – UI/UX Design Specification

Adaptive learning and smart revision for university students by using Jetpack Compose + Material Design 3.
This document describes the design **as implemented** in the project (file names are given so each rule can be checked in code).

**Design goals** – (1) make the *next useful action* obvious, (2) keep feedback supportive, never punitive, (3) be readable for everyone (contrast, font scaling, TalkBack), (4) stay calm and minimal: lavender and white, no decorative clutter.

---

## 1. Visual language

### 1.1 Colour tokens (`ui/theme/Color.kt`, `Theme.kt`)

| Token | Light | Dark | Used for |
|---|---|---|---|
| `background` | #F7F4FF | #14111C | Page background (very pale lavender) |
| `surface` | #FFFFFF | #1C1826 | Cards, navigation bar |
| `surfaceVariant` | #EFE9FF | #2A2438 | KPI cards, secondary cards |
| `primary` | #6B54B8 | #CDBFFF | Buttons, progress, links, icons |
| `onPrimary` | #FFFFFF | #2F1D6B | Text on primary buttons |
| `primaryContainer` | #E6DEFF | #473A80 | Highlight cards, selected items, progress tracks |
| `onPrimaryContainer` | #2B1B66 | #E8DEFF | Text on highlight cards |
| `onSurface` | #1D1B26 | #E8E3F2 | Body text |
| `onSurfaceVariant` / `secondary` | #5A5670 | #C7C0D8 | Secondary text |
| `outline` | #7B7690 | #948DAA | Borders of interactive controls |
| `outlineVariant` | #D8D0EE | #3B3450 | Decorative dividers/card borders only |
| `error` | #B3261E | #F2B8B5 | Error icons, destructive button |
| Feedback: correct | #DFF4E4 / text #0F5132 | #1E4D33 / text #BDF0CE | Correct answer |
| Feedback: incorrect | #FBE4E4 / text #8A1C1C | #5C2222 / text #FFC9C9 | Incorrect answer |

Feedback colours live in `FeedbackColors` (a `CompositionLocal`) because Material 3 has no "success" slot. **Colour is never the only signal**: correct/incorrect also use an icon (check / cross) and words ("Correct answer", "Your answer").

### 1.2 Measured contrast (WCAG 2.x formula)

Ratios were calculated from the hex values above (not estimated). Text needs 4.5:1; UI-component boundaries need 3:1.

**Light theme**

| Use | Foreground | Background | Ratio | Needs | Result |
|---|---|---|---|---|---|
| Body text | `onSurface` #1D1B26 | `background` #F7F4FF | **15.6:1** | 4.5:1 | Pass |
| Body text on cards | `onSurface` #1D1B26 | `surface` #FFFFFF | **17.0:1** | 4.5:1 | Pass |
| Secondary text | `onSurfaceVariant` #5A5670 | `background` #F7F4FF | **6.4:1** | 4.5:1 | Pass |
| Secondary text on tinted cards | `onSurfaceVariant` #5A5670 | `surfaceVariant` #EFE9FF | **5.9:1** | 4.5:1 | Pass |
| Button label | `onPrimary` #FFFFFF | `primary` #6B54B8 | **5.9:1** | 4.5:1 | Pass |
| Primary as text/icon on page | `primary` #6B54B8 | `background` #F7F4FF | **5.4:1** | 4.5:1 | Pass |
| Text on highlight cards | `onPrimaryContainer` #2B1B66 | `primaryContainer` #E6DEFF | **11.2:1** | 4.5:1 | Pass |
| "Correct" feedback | `onCorrect` #0F5132 | `correctContainer` #DFF4E4 | **8.1:1** | 4.5:1 | Pass |
| "Incorrect" feedback | `onIncorrect` #8A1C1C | `incorrectContainer` #FBE4E4 | **7.7:1** | 4.5:1 | Pass |
| Outline (UI boundary, needs 3:1) | `outline` #7B7690 | `surface` #FFFFFF | **4.3:1** | 3.0:1 | Pass |

**Dark theme**

| Use | Foreground | Background | Ratio | Needs | Result |
|---|---|---|---|---|---|
| Body text | `onSurface` #E8E3F2 | `background` #14111C | **14.8:1** | 4.5:1 | Pass |
| Body text on cards | `onSurface` #E8E3F2 | `surface` #1C1826 | **13.8:1** | 4.5:1 | Pass |
| Secondary text | `onSurfaceVariant` #C7C0D8 | `background` #14111C | **10.6:1** | 4.5:1 | Pass |
| Secondary text on tinted cards | `onSurfaceVariant` #C7C0D8 | `surfaceVariant` #2A2438 | **8.5:1** | 4.5:1 | Pass |
| Button label | `onPrimary` #2F1D6B | `primary` #CDBFFF | **8.3:1** | 4.5:1 | Pass |
| Primary as text/icon on page | `primary` #CDBFFF | `background` #14111C | **11.1:1** | 4.5:1 | Pass |
| Text on highlight cards | `onPrimaryContainer` #E8DEFF | `primaryContainer` #473A80 | **7.5:1** | 4.5:1 | Pass |
| "Correct" feedback | `onCorrect` #BDF0CE | `correctContainer` #1E4D33 | **7.6:1** | 4.5:1 | Pass |
| "Incorrect" feedback | `onIncorrect` #FFC9C9 | `incorrectContainer` #5C2222 | **8.5:1** | 4.5:1 | Pass |
| Outline (UI boundary, needs 3:1) | `outline` #948DAA | `surface` #1C1826 | **5.5:1** | 3.0:1 | Pass |

Other combinations used in the UI were also checked: `primary` on `primaryContainer` 4.5:1 (light) / 5.7:1 (dark); `primary` on `surfaceVariant` 5.0:1 / 8.9:1; `onSurfaceVariant` on `primaryContainer` 5.4:1 (light). 
*Known limitation:* `outlineVariant` against the background is only 1.4:1, so it is used for **decoration only**. Every control is identified by something else (radio button, chip fill, icon), never by that border.

### 1.3 Typography (`ui/theme/Type.kt`)

System sans-serif (no download, works offline, all scripts). All sizes are `sp`, so they follow the user's system font size.

| Style | Size / line height | Weight | Used for |
|---|---|---|---|
| headlineLarge | 32 / 40 | Bold | Quiz score |
| headlineMedium | 28 / 36 | Bold | Greeting |
| headlineSmall | 24 / 32 | SemiBold | Screen titles, KPI numbers |
| titleLarge | 22 / 28 | SemiBold | Question text, card titles |
| titleMedium | 16 / 24 | SemiBold | Section titles |
| titleSmall | 14 / 20 | Medium | Item titles, option labels |
| bodyLarge | 16 / 24 | Regular | Main reading text |
| bodyMedium | 14 / 20 | Regular | Explanations |
| bodySmall | 12 / 16 | Regular | Hints, captions |
| labelLarge / labelMedium | 14 / 12 | Medium | Chips, badges, small labels |

### 1.4 Shape, spacing, elevation

| Token | Value |
|---|---|
| Cards | 20 dp corner radius, 1 dp elevation (`StudyCard`) |
| Answer options / choice cards | 16 dp radius, 1–2 dp border |
| Flashcard | 24 dp radius, 2 dp shadow |
| Page padding | 20 dp horizontal, 16 dp vertical |
| Vertical rhythm between blocks | 16 dp (8 dp inside cards) |
| Minimum touch target | 48 dp (answer options 56 dp; review buttons 56 dp) |
| Maximum content width | 720 dp, centred (`ScreenColumn`) |

---

## 2. Navigation (`ui/navigation/`, `ui/StudyFlowApp.kt`)

Four bottom tabs: **Home · Learn · Progress · Settings**. All other screens are pushed on top and hide the bottom bar.

```mermaid
flowchart LR
  Home -->|Start Quiz / Choose a quiz| Learn
  Home --> Revision[Smart Revision]
  Home --> Timer[Focus Timer]
  Home --> Calendar
  Home --> Lofi[Lofi Music]
  Learn -->|Start quiz| Quiz
  Learn --> Revision
  Learn --> History[Quiz History]
  Quiz -->|finish: replaces Quiz| Results[Quiz Results]
  Results -->|Retry: replaces Results| Quiz
  Results --> Revision
  Results -->|Back to Home| Home
  History --> Results
  Progress --> History
  Timer --> Lofi
```

| Behaviour | How it is done |
|---|---|
| Type-safe routes | `@Serializable` objects/classes (`QuizRoute(categoryId, difficulty, questionCount, savedOnly)`, `QuizResultsRoute(sessionId)`) |
| No duplicate destinations | `launchSingleTop`; the selected tab ignores taps; `navigateSafely` ignores a second tap until the screen is RESUMED |
| Tab state kept | `popUpTo(start){saveState}` + `restoreState` → each tab remembers scroll position |
| Back from a tab | Returns to Home, then exits |
| Quiz → Results | `popUpTo<QuizRoute>{inclusive}` so Back never returns to a finished quiz |
| Abandon confirmation | `BackHandler` + close icon show "Leave this quiz?" (Keep going / Leave quiz) while a quiz is active or unsaved |
| Rotation | ViewModels survive; the quiz keeps its question order |
| Focus timer | Activity-scoped ViewModel: keeps running while you move around the app |

---

## 3. Screens

### 3.1 Home (landing page) – `ui/home/HomeScreen.kt`

**Purpose:** show today's status and the single best next action.

```
ScreenColumn (scroll, max 720 dp)
├─ Greeting (headlineMedium: Good morning/afternoon/evening) + subtitle
├─ DailyGoalCard            "12 of 20 questions", LinearProgressIndicator, supportive sentence
├─ RecommendationCard       (primaryContainer) subject + level, WHY text, [Choose a quiz]
├─ SectionTitle "Quick actions"
│   ├─ Row: [Start Quiz] [Smart Revision · N cards due]
│   ├─ Row: [Focus Timer] [Academic Calendar]
│   └─ Row: [Lofi Music]
├─ ExamCard                 next exam period from Room, "Starts in N days" / "Happening now"
└─ MotivationCard           daily message (quote API, offline fallback) + [Show another message]
```

All numbers come from `HomeViewModel` (Room + DataStore). Wording is supportive: "8 more to reach today's goal – at your own pace", never "you're behind".

### 3.2 Learn – `ui/learn/LearnScreen.kt` (+ `ui/quiz/QuizScreen.kt`)

**Learn tab = setup.**
```
Header "Learn"
├─ Subject: 5 ChoiceCards (radio semantics) – Computer Science, Mathematics, Science, General Knowledge, Geography
│   └─ "Suggested" badge on the recommended subject; banner when extra revision is advised
├─ Difficulty: FilterChips Easy | Medium | Hard
│   └─ Card: "Suggested level: Medium" + explanation; if overridden → "You chose Hard…" + [Use suggested level]
├─ Number of questions: Slider 5–20
├─ Offline card: switch "Practise saved questions" + saved count + source explanation
├─ [Start quiz]  (disabled with explanation if < 3 saved questions in offline mode)
└─ Shortcuts: [Smart Revision] [Quiz History]
```

**Quiz screen (full screen, no bottom bar).**
```
Header: [✕ Exit quiz]  "Quiz"                 [Time 01:25] (optional)
├─ Source badge: ☁ Online questions (Open Trivia DB)  |  ▭ Saved questions from this device
├─ Notice banner (e.g. "You appear to be offline, so these are saved questions")
├─ "Question 3 of 10" + LinearProgressIndicator
├─ Question card
├─ 4 answer options (≥56 dp)
├─ Feedback card (after answering, announced politely to TalkBack)
└─ [Next question] / [See results]
```

**Interaction states of an answer option:** *idle* → tap → *locked*: correct option = green container + ✔ + "Correct answer"; a wrong pick = red container + ✖ + "Your answer"; others stay neutral. Further taps are ignored (the ViewModel locks the answer; the score cannot be counted twice). Feedback wording: "Correct! Well done." or "Not quite – mistakes help us learn." + the correct answer + "This question will be added to Smart Revision."

States: Loading ("Preparing your questions…", may wait up to 5 s because of the API rate limit) · Error (message + Try again + Back) · Saving · Save error (Try again / Leave without saving).

### 3.3 Quiz Results – `ui/results/ResultsScreen.kt`

```
Header "Quiz results" – subject · difficulty   [←]
├─ Score card (primaryContainer): "7 / 10" + supportive sentence
├─ KPI row: Accuracy %  |  Time mm:ss
├─ Banner: "N questions were added to Smart Revision…"  (or "No mistakes this time…")
├─ "Review your mistakes": per mistake → question, ✖ Your answer, ✔ Correct answer
└─ [Retry quiz] [Go to Smart Revision] [Back to Home]
```
Encouragement is given for every score band; no score is called "bad" or "failed".

### 3.4 Smart Revision – `ui/revision/RevisionScreen.kt`

```
Header "Smart Revision" – Flashcards from questions you missed   [←]
├─ KPI row: Due today | Mastered (of N cards)
├─ "Reviewed today: 2 of 5" + progress bar
├─ Flashcard (24 dp, ≥220 dp tall): tap to flip  Question → Answer
├─ After flipping: [Review Again]  [I Know This]
├─ Schedule hint: 1, 3, 7, 14 days
└─ Banner: "Flashcards are stored on this device, so you can revise offline."
```
Empty states: **No flashcards yet** (explains how cards are made, button to start a quiz) and **All caught up** (explains the schedule).

### 3.5 Progress (statistics) – `ui/progress/ProgressScreen.kt`, `Charts.kt`

```
Header "Progress"
├─ Filter chips: Week | Month | All time
├─ KPI grid (FlowRow: 2–4 per row by width): quizzes, questions answered, correct, incorrect,
│                                          overall accuracy, average score, study time, flashcards reviewed
├─ Weekly activity bar chart: each bar has its number printed; text summary below
├─ Subject performance: label + "80% (16/20)" + progress bar per subject
├─ Strongest subject | Needs more practice
├─ Recent quizzes (5)  [View full quiz history]
```
*No data:* an empty-state card explains what will appear. Accuracy shows "–" (not a misleading 0%) until something is answered.
*Accessibility:* the chart is announced as one sentence ("30 questions answered over 4 active days. Busiest day: Tuesday with 12."), identical to the visible caption.

### 3.6 Settings – `ui/settings/SettingsScreen.kt`

```
Appearance      Theme: [System | Light | Dark]  (segmented)
Learning        Default difficulty: Suggested | Easy | Medium | Hard
                Questions per quiz (slider) · Daily goal (slider) · Show quiz timer (switch)
Focus timer     Focus 15/25/45 · Break 5/10/15
Privacy & data  What is stored · What goes over the internet · What is NOT done
                [Delete learning history] → confirmation dialog
Accessibility   Explanation + shortcut to Android accessibility settings
Fairness        How difficulty suggestions work (the three rules)
About           Credits and licences
```

### 3.7 Supporting features (kept from Assessment 1)

| Screen | Changes |
|---|---|
| **Focus Timer** (`ui/timer`) | Same ring + Focus/Break modes. Now: durations persist; each completed focus session is saved and counts toward study time; keeps running across navigation. |
| **Academic Calendar** (`ui/calendar`) | Same trimesters/months/official-link card. Now: dates are real `LocalDate`s in Room (so the Home screen can find the next exam), colours are theme-aware, and every event type is also written as text. |
| **Quiz History** (`ui/history`) | New list of past quizzes; tap to reopen results. |

### 3.8 Lofi Music session – `ui/lofi`

An **optional** study-music player reachable from Home and the Focus Timer.
- Streams **existing Creative Commons lofi tracks** from the Jamendo catalogue. It does **not** generate music: no mainstream free service generates audio on demand without keys, cost and sending prompts to a third party, which would conflict with the privacy goals.
- Controls: previous / play-pause / next (≥56 dp, labelled). Shows title, artist, and links to the track page and licence (attribution).
- **Never autoplays.** Pauses on audio-focus loss and when the app goes to the background (no foreground service needed).
- States: no client ID configured (setup instructions), loading, network error + retry, playback error.

---

## 4. Responsive behaviour

- Content is capped at 720 dp and centred, so tablets/foldables do not stretch text lines.
- KPI cards wrap with `FlowRow` (min 140 dp each).
- Bottom navigation is used on all sizes (a NavigationRail variant is a possible future enhancement, not implemented).
- Font scaling: no fixed heights on text containers; cards grow with content.

## 5. Accessibility checklist

- [x] Contrast ≥ 4.5:1 for text in light and dark (section 1.2)
- [x] Touch targets ≥ 48 dp
- [x] Font scaling via `sp`
- [x] Colour never the only signal (icons + text for feedback, event types, chart numbers)
- [x] Headings marked (`semantics { heading() }`)
- [x] Merged, meaningful descriptions for KPI cards, charts, flashcards, history rows
- [x] Live regions for quiz feedback, errors and banners
- [x] Radio/switch semantics on selectable cards and toggle rows
- [x] No time pressure: the quiz timer can be hidden; no countdowns
- [ ] Not yet verified on a real device with TalkBack – see `docs/TESTING.md` for the manual script
