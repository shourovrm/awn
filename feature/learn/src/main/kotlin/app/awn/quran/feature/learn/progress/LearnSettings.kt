package app.awn.quran.feature.learn.progress

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import app.awn.quran.feature.learn.content.LessonLanguageChoice
import app.awn.quran.feature.learn.course.StudyGoal
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** The user's choices for Learn, kept in a DataStore of their own. */
class LearnSettings(private val dataStore: DataStore<Preferences>) {

    /** How many skip-free hifz completions, on that many different days, make an ayah memorised. */
    val memorisationThreshold: Flow<Int> =
        dataStore.data.map { preferences ->
            preferences[MEMORISATION_THRESHOLD_KEY] ?: DEFAULT_MEMORISATION_THRESHOLD
        }

    suspend fun setMemorisationThreshold(threshold: Int) {
        dataStore.edit { preferences ->
            preferences[MEMORISATION_THRESHOLD_KEY] =
                threshold.coerceIn(MIN_MEMORISATION_THRESHOLD, MAX_MEMORISATION_THRESHOLD)
        }
    }

    /** Whether the daily "N ayahs to revise" notification is on; off until the user turns it on. */
    val reminderEnabled: Flow<Boolean> = dataStore.data.map { it[REMINDER_ENABLED_KEY] ?: false }

    val reminderHour: Flow<Int> =
        dataStore.data.map { it[REMINDER_HOUR_KEY] ?: DEFAULT_REMINDER_HOUR }

    val reminderMinute: Flow<Int> = dataStore.data.map { it[REMINDER_MINUTE_KEY] ?: 0 }

    suspend fun setReminderEnabled(enabled: Boolean) {
        dataStore.edit { it[REMINDER_ENABLED_KEY] = enabled }
    }

    suspend fun setReminderTime(hour: Int, minute: Int) {
        dataStore.edit {
            it[REMINDER_HOUR_KEY] = hour.coerceIn(0, MAX_HOUR)
            it[REMINDER_MINUTE_KEY] = minute.coerceIn(0, MAX_MINUTE)
        }
    }

    /**
     * The new words a day. A user who chose the old session length keeps it, because 5, 10 and 15
     * are choices here too.
     */
    val newWordsPerDay: Flow<Int> =
        dataStore.data.map { preferences ->
            preferences[NEW_WORDS_PER_DAY_KEY]
                ?: preferences[SESSION_MINUTES_KEY]
                ?: DEFAULT_NEW_WORDS_PER_DAY
        }

    suspend fun setNewWordsPerDay(count: Int) {
        require(count in NEW_WORD_CHOICES) {
            "New words a day must be one of $NEW_WORD_CHOICES."
        }
        dataStore.edit { it[NEW_WORDS_PER_DAY_KEY] = count }
    }

    /** Whether the user said they cannot read the letters yet, which starts the letters course. */
    val includeLetters: Flow<Boolean> = dataStore.data.map { it[INCLUDE_LETTERS_KEY] ?: false }

    suspend fun setIncludeLetters(include: Boolean) {
        dataStore.edit { it[INCLUDE_LETTERS_KEY] = include }
    }

    /** What a user who reads already wants first. */
    val studyGoal: Flow<StudyGoal> =
        dataStore.data.map { preferences ->
            preferences[STUDY_GOAL_KEY]?.let(StudyGoal::valueOf) ?: StudyGoal.Meaning
        }

    suspend fun setStudyGoal(goal: StudyGoal) {
        dataStore.edit { it[STUDY_GOAL_KEY] = goal.name }
    }

    /** Whether the user has been through the first-open choices of the word course. */
    val courseStarted: Flow<Boolean> = dataStore.data.map { it[COURSE_STARTED_KEY] ?: false }

    suspend fun setCourseStarted() {
        dataStore.edit { it[COURSE_STARTED_KEY] = true }
    }

    /** The numbers of the word levels whose completion screen the user has seen. */
    val celebratedLevels: Flow<Set<Int>> =
        dataStore.data.map { preferences ->
            preferences[CELEBRATED_LEVELS_KEY].orEmpty().map(String::toInt).toSet()
        }

    suspend fun markLevelCelebrated(level: Int) {
        dataStore.edit {
            it[CELEBRATED_LEVELS_KEY] = it[CELEBRATED_LEVELS_KEY].orEmpty() + level.toString()
        }
    }

    /** Replaces the seen levels, to clear them and to put them back. */
    suspend fun setCelebratedLevels(levels: Set<Int>) {
        dataStore.edit { it[CELEBRATED_LEVELS_KEY] = levels.map(Int::toString).toSet() }
    }

    /** The language of lesson content; follows the app language until the user picks one. */
    val lessonLanguage: Flow<LessonLanguageChoice> =
        dataStore.data.map { LessonLanguageChoice.fromStoredName(it[LESSON_LANGUAGE_KEY]) }

    suspend fun setLessonLanguage(choice: LessonLanguageChoice) {
        dataStore.edit { it[LESSON_LANGUAGE_KEY] = choice.storedName }
    }

    companion object {
        private val CELEBRATED_LEVELS_KEY = stringSetPreferencesKey("celebrated_levels")
        private val LESSON_LANGUAGE_KEY = stringPreferencesKey("lesson_language")
        val NEW_WORD_CHOICES = listOf(5, 10, 15, 20)
        const val DEFAULT_NEW_WORDS_PER_DAY = 10
        private val NEW_WORDS_PER_DAY_KEY = intPreferencesKey("new_words_per_day")

        /** Only read, to keep the choice of a user who set the session length before. */
        private val SESSION_MINUTES_KEY = intPreferencesKey("session_minutes")
        private val INCLUDE_LETTERS_KEY = booleanPreferencesKey("include_letters")
        private val STUDY_GOAL_KEY = stringPreferencesKey("study_goal")
        private val COURSE_STARTED_KEY = booleanPreferencesKey("course_started")
        const val DEFAULT_REMINDER_HOUR = 20
        private const val MAX_HOUR = 23
        private const val MAX_MINUTE = 59
        private val REMINDER_ENABLED_KEY = booleanPreferencesKey("reminder_enabled")
        private val REMINDER_HOUR_KEY = intPreferencesKey("reminder_hour")
        private val REMINDER_MINUTE_KEY = intPreferencesKey("reminder_minute")

        const val DEFAULT_MEMORISATION_THRESHOLD = 3
        const val MIN_MEMORISATION_THRESHOLD = 1
        const val MAX_MEMORISATION_THRESHOLD = 10
        const val DATASTORE_NAME = "learn_settings"

        private val MEMORISATION_THRESHOLD_KEY = intPreferencesKey("memorisation_threshold")
    }
}
