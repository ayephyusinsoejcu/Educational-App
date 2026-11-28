package au.edu.jcu.assessment.studyflow.data.local

import androidx.room.TypeConverter
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.time.Instant
import java.time.LocalDate

/**
 * Room can only store simple types (numbers, text). These converters teach it how to store
 * the richer Kotlin/Java types used in our entities.
 *  - Instant   <-> epoch milliseconds
 *  - LocalDate <-> epoch day (days since 1970-01-01), which sorts and compares correctly in SQL
 *  - List<String> <-> JSON text (for the incorrect answer options)
 * Enums (Difficulty, RevisionStatus, CalendarEventType) are stored by name; Room handles those itself.
 */
class Converters {
    private val gson = Gson()
    private val stringListType = object : TypeToken<List<String>>() {}.type

    @TypeConverter fun instantToLong(value: Instant?): Long? = value?.toEpochMilli()
    @TypeConverter fun longToInstant(value: Long?): Instant? = value?.let { Instant.ofEpochMilli(it) }

    @TypeConverter fun dateToLong(value: LocalDate?): Long? = value?.toEpochDay()
    @TypeConverter fun longToDate(value: Long?): LocalDate? = value?.let { LocalDate.ofEpochDay(it) }

    @TypeConverter fun listToJson(value: List<String>?): String? = value?.let { gson.toJson(it) }
    @TypeConverter fun jsonToList(value: String?): List<String>? = value?.let { gson.fromJson<List<String>>(it, stringListType) }
}
