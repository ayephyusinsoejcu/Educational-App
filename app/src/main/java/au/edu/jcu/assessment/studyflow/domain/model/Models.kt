package au.edu.jcu.assessment.studyflow.domain.model

import au.edu.jcu.assessment.studyflow.domain.logic.QuizScorer
import java.time.Instant
import java.time.LocalDate
import kotlin.random.Random

/** Quiz difficulty. [apiValue] is the exact string the Open Trivia DB API expects. */
enum class Difficulty(val apiValue: String, val label: String) {
    EASY("easy", "Easy"),
    MEDIUM("medium", "Medium"),
    HARD("hard", "Hard");

    companion object {
        fun fromApi(value: String?): Difficulty? =
            entries.firstOrNull { it.apiValue.equals(value, ignoreCase = true) }
    }
}

/**
 * A study subject. [id] is the Open Trivia DB category id (verified against
 * https://opentdb.com/api_config.php, which lists the categories in this order).
 */
data class Subject(val id: Int, val name: String, val description: String)

object Subjects {
    val InformationTechnology = Subject(18, "Information Technology", "Programming, networks and hardware")
    val Mathematics = Subject(19, "Mathematics", "Numbers, logic and problem solving")
    val Science = Subject(17, "Science", "Chemistry and physics")
    val Psychology = Subject(9, "Psychology", "Mind, behavior and cognitive science")
    val Business = Subject(25, "Business", "Finance, management and economics")

    val all: List<Subject> = listOf(InformationTechnology, Mathematics, Science, Psychology, Business)

    fun byId(id: Int): Subject? = all.firstOrNull { it.id == id }
    fun nameFor(id: Int): String = byId(id)?.name ?: "Subject $id"
}

data class Question(
    val id: String,
    val text: String,
    val categoryId: Int,
    val difficulty: Difficulty,
    val correctAnswer: String,
    val incorrectAnswers: List<String>
) {
    /** Correct + incorrect answers in a random order. A seeded [Random] makes tests deterministic. */
    fun shuffledAnswers(random: Random = Random.Default): List<String> =
        (incorrectAnswers + correctAnswer).shuffled(random)
}

/** What the student chose on the Learn screen. */
data class QuizConfig(
    val subject: Subject,
    val difficulty: Difficulty,
    val questionCount: Int,
    /** True = skip the network and practise questions saved on this device. */
    val practiseSavedOnly: Boolean = false
)

enum class QuestionSource { ONLINE, SAVED }

data class AnsweredQuestion(
    val question: Question,
    val selectedAnswer: String,
    val isCorrect: Boolean
)

/** Everything that must be stored when a quiz finishes. */
data class CompletedQuiz(
    val categoryId: Int,
    val categoryName: String,
    val difficulty: Difficulty,
    val completedAt: Instant,
    val durationSeconds: Long,
    val answers: List<AnsweredQuestion>
)

data class QuizSessionSummary(
    val id: Long,
    val categoryId: Int,
    val categoryName: String,
    val difficulty: Difficulty,
    val completedAt: Instant,
    val durationSeconds: Long,
    val totalQuestions: Int,
    val correctAnswers: Int
) {
    val accuracyPercent: Int get() = QuizScorer.percent(correctAnswers, totalQuestions)
}

data class QuizResultDetail(
    val summary: QuizSessionSummary,
    val answers: List<AnsweredQuestion>
) {
    val mistakes: List<AnsweredQuestion> get() = answers.filter { !it.isCorrect }
}

sealed interface QuizLoadResult {
    data class Success(
        val questions: List<Question>,
        val source: QuestionSource,
        /** Optional explanation shown to the student, e.g. "You are offline, using saved questions". */
        val notice: String? = null
    ) : QuizLoadResult

    data class Failure(val reason: QuizLoadFailure, val message: String) : QuizLoadResult
}

enum class QuizLoadFailure {
    NO_CONNECTION_AND_NO_SAVED,
    INSUFFICIENT_SAVED,
    RATE_LIMITED,
    NOT_ENOUGH_QUESTIONS,
    SERVER_ERROR,
    INVALID_RESPONSE
}

// ---------- Revision ----------

enum class RevisionStatus { LEARNING, MASTERED }

data class RevisionCard(
    val id: Long,
    val questionId: String,
    val intervalDays: Int,
    val nextReviewDate: LocalDate,
    val status: RevisionStatus,
    val timesReviewed: Int,
    val lastReviewedOn: LocalDate?
)

data class RevisionCardWithQuestion(val card: RevisionCard, val question: Question)

data class RevisionSummary(
    val dueToday: Int,
    val reviewedToday: Int,
    val totalCards: Int,
    val masteredCards: Int
) {
    /** 0f..1f share of today's cards already reviewed (0 when nothing was due). */
    val progress: Float
        get() = if (dueToday + reviewedToday == 0) 0f else reviewedToday.toFloat() / (dueToday + reviewedToday)
}

// ---------- Statistics ----------

enum class StatsPeriod(val label: String) { WEEK("Week"), MONTH("Month"), ALL("All time") }

data class SubjectAccuracy(
    val categoryId: Int,
    val categoryName: String,
    val answered: Int,
    val correct: Int
) {
    val accuracyPercent: Int get() = QuizScorer.percent(correct, answered)
}

data class DailyActivity(val date: LocalDate, val questionsAnswered: Int)

data class LearningStatistics(
    val period: StatsPeriod,
    val completedQuizzes: Int,
    val totalAnswered: Int,
    val correctAnswers: Int,
    val incorrectAnswers: Int,
    /** Null when nothing has been answered yet, so the UI shows "—" instead of a misleading 0%. */
    val accuracyPercent: Int?,
    val averageScorePercent: Int?,
    val studySeconds: Long,
    val weeklyActivity: List<DailyActivity>,
    val subjects: List<SubjectAccuracy>,
    val strongestSubject: SubjectAccuracy?,
    val weakestSubject: SubjectAccuracy?,
    val recentQuizzes: List<QuizSessionSummary>,
    val flashcardsReviewed: Int,
    val flashcardsMastered: Int
) {
    val hasData: Boolean get() = totalAnswered > 0 || studySeconds > 0 || flashcardsReviewed > 0
}

// ---------- Calendar ----------

enum class CalendarEventType(val label: String) {
    PUBLIC_HOLIDAY("Holiday"),
    ORIENTATION("Orientation"),
    TEACHING("Teaching"),
    CENSUS("Census"),
    STUDY_WEEK("Study week"),
    EXAM("Exam"),
    RESULTS("Results"),
    SUPP_EXAM("Supp. exam"),
    DEADLINE("Deadline")
}

data class CalendarEvent(
    val id: Long,
    val title: String,
    val startDate: LocalDate,
    val endDate: LocalDate,
    val type: CalendarEventType,
    val trimesterCode: String
)

/** Static description of a JCU Singapore trimester (kept from the Assessment 1 calendar). */
data class TrimesterInfo(
    val code: String,
    val studyPeriod: String,
    val title: String,
    val durationText: String,
    val orientation: String,
    val teaching: String,
    val census: String,
    val exams: String,
    val results: String
)

// ---------- Settings ----------

enum class ThemeMode(val label: String) { SYSTEM("System"), LIGHT("Light"), DARK("Dark") }

/** ADAPTIVE = follow the recommendation; the others fix the starting difficulty. */
enum class DefaultDifficulty(val label: String) {
    ADAPTIVE("Suggested"), EASY("Easy"), MEDIUM("Medium"), HARD("Hard")
}

data class UserSettings(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val defaultDifficulty: DefaultDifficulty = DefaultDifficulty.ADAPTIVE,
    val questionCount: Int = 10,
    val dailyGoal: Int = 20,
    val showQuizTimer: Boolean = true,
    val focusMinutes: Int = 25,
    val breakMinutes: Int = 5
) {
    companion object {
        val QUESTION_COUNT_RANGE = 5..20
        val DAILY_GOAL_RANGE = 5..100
        val FOCUS_OPTIONS = listOf(15, 25, 45)
        val BREAK_OPTIONS = listOf(5, 10, 15)
    }
}

// ---------- Motivation + Lofi ----------

data class MotivationMessage(val text: String, val author: String?, val isOnline: Boolean)

data class LofiTrack(
    val id: String,
    val title: String,
    val artist: String,
    val audioUrl: String,
    val durationSeconds: Int,
    val licenseUrl: String?,
    val pageUrl: String?
)

/** Shared quiz rules (used by the repository AND the UI, so they can never disagree). */
object QuizLimits {
    /** Fewest saved questions needed to practise offline. */
    const val MIN_PLAYABLE_QUESTIONS = 3
}
