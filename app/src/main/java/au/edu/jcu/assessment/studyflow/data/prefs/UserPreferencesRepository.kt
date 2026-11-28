package au.edu.jcu.assessment.studyflow.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import au.edu.jcu.assessment.studyflow.domain.model.DefaultDifficulty
import au.edu.jcu.assessment.studyflow.domain.model.ThemeMode
import au.edu.jcu.assessment.studyflow.domain.model.UserSettings
import au.edu.jcu.assessment.studyflow.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "studyflow_settings")

/** Preferences DataStore implementation. Settings are stored only on the device. */
class UserPreferencesRepository(private val dataStore: DataStore<Preferences>) : SettingsRepository {

    constructor(context: Context) : this(context.applicationContext.settingsDataStore)

    private object Keys {
        val theme = stringPreferencesKey("theme_mode")
        val difficulty = stringPreferencesKey("default_difficulty")
        val questionCount = intPreferencesKey("question_count")
        val dailyGoal = intPreferencesKey("daily_goal")
        val showTimer = booleanPreferencesKey("show_quiz_timer")
        val focusMinutes = intPreferencesKey("focus_minutes")
        val breakMinutes = intPreferencesKey("break_minutes")
    }

    override val settings: Flow<UserSettings> = dataStore.data
        .catch { e -> if (e is IOException) emit(androidx.datastore.preferences.core.emptyPreferences()) else throw e }
        .map { it.toSettings() }

    /** Read-modify-write inside DataStore's own edit block, so updates are atomic. */
    override suspend fun update(transform: (UserSettings) -> UserSettings) {
        dataStore.edit { prefs ->
            val updated = transform(prefs.toSettings())
            prefs[Keys.theme] = updated.themeMode.name
            prefs[Keys.difficulty] = updated.defaultDifficulty.name
            prefs[Keys.questionCount] = updated.questionCount
            prefs[Keys.dailyGoal] = updated.dailyGoal
            prefs[Keys.showTimer] = updated.showQuizTimer
            prefs[Keys.focusMinutes] = updated.focusMinutes
            prefs[Keys.breakMinutes] = updated.breakMinutes
        }
    }

    private fun Preferences.toSettings(): UserSettings {
        val defaults = UserSettings()
        return UserSettings(
            themeMode = this[Keys.theme]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: defaults.themeMode,
            defaultDifficulty = this[Keys.difficulty]?.let { runCatching { DefaultDifficulty.valueOf(it) }.getOrNull() }
                ?: defaults.defaultDifficulty,
            questionCount = (this[Keys.questionCount] ?: defaults.questionCount).coerceIn(UserSettings.QUESTION_COUNT_RANGE),
            dailyGoal = (this[Keys.dailyGoal] ?: defaults.dailyGoal).coerceIn(UserSettings.DAILY_GOAL_RANGE),
            showQuizTimer = this[Keys.showTimer] ?: defaults.showQuizTimer,
            focusMinutes = this[Keys.focusMinutes] ?: defaults.focusMinutes,
            breakMinutes = this[Keys.breakMinutes] ?: defaults.breakMinutes
        )
    }
}
