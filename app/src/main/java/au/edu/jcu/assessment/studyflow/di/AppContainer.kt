package au.edu.jcu.assessment.studyflow.di

import android.content.Context
import au.edu.jcu.assessment.studyflow.data.audio.AndroidLofiPlayerController
import au.edu.jcu.assessment.studyflow.data.local.StudyFlowDatabase
import au.edu.jcu.assessment.studyflow.data.prefs.UserPreferencesRepository
import au.edu.jcu.assessment.studyflow.data.remote.JamendoApi
import au.edu.jcu.assessment.studyflow.data.remote.OpenTriviaApi
import au.edu.jcu.assessment.studyflow.data.remote.QuizRemoteDataSource
import au.edu.jcu.assessment.studyflow.data.remote.QuoteApi
import au.edu.jcu.assessment.studyflow.data.repository.CalendarRepositoryImpl
import au.edu.jcu.assessment.studyflow.data.repository.LearningHistoryRepositoryImpl
import au.edu.jcu.assessment.studyflow.data.repository.LofiRepositoryImpl
import au.edu.jcu.assessment.studyflow.data.repository.MotivationRepositoryImpl
import au.edu.jcu.assessment.studyflow.data.repository.QuizRepositoryImpl
import au.edu.jcu.assessment.studyflow.data.repository.RecommendationRepositoryImpl
import au.edu.jcu.assessment.studyflow.data.repository.RevisionRepositoryImpl
import au.edu.jcu.assessment.studyflow.data.repository.StatisticsRepositoryImpl
import au.edu.jcu.assessment.studyflow.data.repository.StudySessionRepositoryImpl
import au.edu.jcu.assessment.studyflow.data.time.AndroidMonotonicClock
import au.edu.jcu.assessment.studyflow.domain.logic.DifficultyRecommender
import au.edu.jcu.assessment.studyflow.domain.logic.RevisionScheduler
import au.edu.jcu.assessment.studyflow.domain.repository.CalendarRepository
import au.edu.jcu.assessment.studyflow.domain.repository.LearningHistoryRepository
import au.edu.jcu.assessment.studyflow.domain.repository.LofiPlayerController
import au.edu.jcu.assessment.studyflow.domain.repository.MotivationRepository
import au.edu.jcu.assessment.studyflow.domain.repository.QuizRepository
import au.edu.jcu.assessment.studyflow.domain.repository.RecommendationRepository
import au.edu.jcu.assessment.studyflow.domain.repository.RevisionRepository
import au.edu.jcu.assessment.studyflow.domain.repository.SettingsRepository
import au.edu.jcu.assessment.studyflow.domain.repository.StatisticsRepository
import au.edu.jcu.assessment.studyflow.domain.repository.StudySessionRepository
import au.edu.jcu.assessment.studyflow.domain.time.MonotonicClock
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.time.Clock
import java.util.concurrent.TimeUnit

/**
 * Manual dependency injection container.
 *
 * WHY an interface: the UI only asks for "a QuizRepository", never "the Room-backed one".
 * Tests build a FakeAppContainer with fake repositories, so UI tests never need a database or the internet.
 * Every class receives what it needs through its CONSTRUCTOR; nothing creates its own dependencies.
 */
interface AppContainer {
    val clock: Clock
    val monotonicClock: MonotonicClock
    val settingsRepository: SettingsRepository
    val quizRepository: QuizRepository
    val revisionRepository: RevisionRepository
    val statisticsRepository: StatisticsRepository
    val recommendationRepository: RecommendationRepository
    val calendarRepository: CalendarRepository
    val studySessionRepository: StudySessionRepository
    val learningHistoryRepository: LearningHistoryRepository
    val motivationRepository: MotivationRepository
    val lofiPlayerController: LofiPlayerController
}

/** Production wiring: real Room database, real Retrofit services, real DataStore. Everything is created lazily, once. */
class DefaultAppContainer(private val context: Context) : AppContainer {

    override val clock: Clock = Clock.systemDefaultZone()
    override val monotonicClock: MonotonicClock = AndroidMonotonicClock()

    private val database: StudyFlowDatabase by lazy { StudyFlowDatabase.create(context) }

    private val okHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    private fun retrofit(baseUrl: String): Retrofit = Retrofit.Builder()
        .baseUrl(baseUrl)
        .client(okHttpClient)
        .addConverterFactory(GsonConverterFactory.create())
        .build()

    private val openTriviaApi: OpenTriviaApi by lazy { retrofit("https://opentdb.com/").create(OpenTriviaApi::class.java) }
    private val quoteApi: QuoteApi by lazy { retrofit("https://dummyjson.com/").create(QuoteApi::class.java) }
    private val jamendoApi: JamendoApi by lazy { retrofit("https://api.jamendo.com/v3.0/").create(JamendoApi::class.java) }

    private val revisionScheduler = RevisionScheduler()
    private val difficultyRecommender = DifficultyRecommender()

    override val settingsRepository: SettingsRepository by lazy { UserPreferencesRepository(context) }

    override val quizRepository: QuizRepository by lazy {
        QuizRepositoryImpl(database, QuizRemoteDataSource(openTriviaApi, monotonicClock), revisionScheduler, clock)
    }
    override val revisionRepository: RevisionRepository by lazy { RevisionRepositoryImpl(database, revisionScheduler, clock) }
    override val statisticsRepository: StatisticsRepository by lazy { StatisticsRepositoryImpl(database, clock) }
    override val recommendationRepository: RecommendationRepository by lazy {
        RecommendationRepositoryImpl(database, difficultyRecommender)
    }
    override val calendarRepository: CalendarRepository by lazy { CalendarRepositoryImpl(database, clock) }
    override val studySessionRepository: StudySessionRepository by lazy { StudySessionRepositoryImpl(database, clock) }
    override val learningHistoryRepository: LearningHistoryRepository by lazy { LearningHistoryRepositoryImpl(database) }
    override val motivationRepository: MotivationRepository by lazy { MotivationRepositoryImpl(quoteApi, clock) }
    override val lofiPlayerController: LofiPlayerController by lazy {
        AndroidLofiPlayerController(context, LofiRepositoryImpl(jamendoApi))
    }
}
