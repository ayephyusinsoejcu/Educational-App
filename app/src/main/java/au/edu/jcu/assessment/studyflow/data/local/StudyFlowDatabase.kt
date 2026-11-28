package au.edu.jcu.assessment.studyflow.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import au.edu.jcu.assessment.studyflow.data.local.dao.CalendarDao
import au.edu.jcu.assessment.studyflow.data.local.dao.LearningHistoryDao
import au.edu.jcu.assessment.studyflow.data.local.dao.QuizDao
import au.edu.jcu.assessment.studyflow.data.local.dao.RevisionDao
import au.edu.jcu.assessment.studyflow.data.local.dao.StatisticsDao
import au.edu.jcu.assessment.studyflow.data.local.dao.StudySessionDao
import au.edu.jcu.assessment.studyflow.data.local.entity.AnswerRecordEntity
import au.edu.jcu.assessment.studyflow.data.local.entity.CalendarEventEntity
import au.edu.jcu.assessment.studyflow.data.local.entity.QuestionEntity
import au.edu.jcu.assessment.studyflow.data.local.entity.QuizSessionEntity
import au.edu.jcu.assessment.studyflow.data.local.entity.RevisionCardEntity
import au.edu.jcu.assessment.studyflow.data.local.entity.StudySessionEntity

@Database(
    entities = [
        QuizSessionEntity::class,
        QuestionEntity::class,
        AnswerRecordEntity::class,
        RevisionCardEntity::class,
        StudySessionEntity::class,
        CalendarEventEntity::class
    ],
    version = 1,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class StudyFlowDatabase : RoomDatabase() {
    abstract fun quizDao(): QuizDao
    abstract fun statisticsDao(): StatisticsDao
    abstract fun revisionDao(): RevisionDao
    abstract fun studySessionDao(): StudySessionDao
    abstract fun calendarDao(): CalendarDao
    abstract fun learningHistoryDao(): LearningHistoryDao

    companion object {
        private const val NAME = "studyflow.db"

        fun create(context: Context): StudyFlowDatabase =
            Room.databaseBuilder(context.applicationContext, StudyFlowDatabase::class.java, NAME).build()
    }
}
