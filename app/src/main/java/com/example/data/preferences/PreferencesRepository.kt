package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.AccentTheme
import com.example.ui.theme.FontSizePreference
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.studyMateDataStore: DataStore<Preferences> by preferencesDataStore(name = "studymate_preferences")

data class UserPreferences(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val accentTheme: AccentTheme = AccentTheme.INDIGO,
    val fontSize: FontSizePreference = FontSizePreference.NORMAL,
    val language: String = "English",
    val currency: String = "USD ($)",
    val notificationsEnabled: Boolean = true,
    val pomodoroStudyMinutes: Int = 25,
    val shortBreakMinutes: Int = 5,
    val longBreakMinutes: Int = 15,
    val defaultDailyGoalMinutes: Int = 120,
    val attendanceTargetPercent: Double = 75.0,
    val gradingSystem: String = "Percentage",
    val weekStartDay: Int = 1,
    val focusModeEnabled: Boolean = false,
    val isAuthenticated: Boolean = false,
    val authProvider: String = "",
    val authEmail: String = "",
    val authDisplayName: String = "",
    val authPhotoUrl: String = ""
)

data class NoteDraft(
    val noteId: Long = 0L,
    val title: String = "",
    val content: String = "",
    val subjectId: Long? = null,
    val folderName: String = "General",
    val updatedAtMillis: Long = 0L
)

data class PersistedTimerState(
    val isRunning: Boolean = false,
    val isPaused: Boolean = false,
    val phase: String = "STUDY", // STUDY, SHORT_BREAK, LONG_BREAK
    val mode: String = "POMODORO", // POMODORO, CUSTOM, FOCUS
    val plannedMinutes: Int = 25,
    val remainingSeconds: Int = 25 * 60,
    val endEpochMillis: Long = 0L,
    val startedAtMillis: Long = 0L,
    val subjectId: Long? = null,
    val completedPomodoros: Int = 0
)

class PreferencesRepository(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACCENT_THEME = stringPreferencesKey("accent_theme")
        val FONT_SIZE = stringPreferencesKey("font_size")
        val LANGUAGE = stringPreferencesKey("language")
        val CURRENCY = stringPreferencesKey("currency")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val POMODORO_STUDY_MIN = intPreferencesKey("pomodoro_study_min")
        val SHORT_BREAK_MIN = intPreferencesKey("short_break_min")
        val LONG_BREAK_MIN = intPreferencesKey("long_break_min")
        val DEFAULT_DAILY_GOAL_MIN = intPreferencesKey("default_daily_goal_min")
        val ATTENDANCE_TARGET = doublePreferencesKey("attendance_target")
        val GRADING_SYSTEM = stringPreferencesKey("grading_system")
        val WEEK_START_DAY = intPreferencesKey("week_start_day")
        val FOCUS_MODE = booleanPreferencesKey("focus_mode")

        // Note draft recovery
        val DRAFT_NOTE_ID = longPreferencesKey("draft_note_id")
        val DRAFT_TITLE = stringPreferencesKey("draft_title")
        val DRAFT_CONTENT = stringPreferencesKey("draft_content")
        val DRAFT_SUBJECT_ID = longPreferencesKey("draft_subject_id")
        val DRAFT_FOLDER = stringPreferencesKey("draft_folder")
        val DRAFT_UPDATED_AT = longPreferencesKey("draft_updated_at")

        // Background-safe Timer state
        val TIMER_RUNNING = booleanPreferencesKey("timer_running")
        val TIMER_PAUSED = booleanPreferencesKey("timer_paused")
        val TIMER_PHASE = stringPreferencesKey("timer_phase")
        val TIMER_MODE = stringPreferencesKey("timer_mode")
        val TIMER_PLANNED_MIN = intPreferencesKey("timer_planned_min")
        val TIMER_REMAINING_SEC = intPreferencesKey("timer_remaining_sec")
        val TIMER_END_MILLIS = longPreferencesKey("timer_end_millis")
        val TIMER_STARTED_MILLIS = longPreferencesKey("timer_started_millis")
        val TIMER_SUBJECT_ID = longPreferencesKey("timer_subject_id")
        val TIMER_POMODORO_COUNT = intPreferencesKey("timer_pomodoro_count")

        // Auth session state
        val IS_AUTHENTICATED = booleanPreferencesKey("is_authenticated")
        val AUTH_PROVIDER = stringPreferencesKey("auth_provider")
        val AUTH_EMAIL = stringPreferencesKey("auth_email")
        val AUTH_DISPLAY_NAME = stringPreferencesKey("auth_display_name")
        val AUTH_PHOTO_URL = stringPreferencesKey("auth_photo_url")
    }

    val preferencesFlow: Flow<UserPreferences> = context.studyMateDataStore.data.map { p ->
        UserPreferences(
            themeMode = runCatching { ThemeMode.valueOf(p[Keys.THEME_MODE] ?: "SYSTEM") }.getOrDefault(ThemeMode.SYSTEM),
            accentTheme = runCatching { AccentTheme.valueOf(p[Keys.ACCENT_THEME] ?: "INDIGO") }.getOrDefault(AccentTheme.INDIGO),
            fontSize = runCatching { FontSizePreference.valueOf(p[Keys.FONT_SIZE] ?: "NORMAL") }.getOrDefault(FontSizePreference.NORMAL),
            language = p[Keys.LANGUAGE] ?: "English",
            currency = p[Keys.CURRENCY] ?: "USD ($)",
            notificationsEnabled = p[Keys.NOTIFICATIONS_ENABLED] ?: true,
            pomodoroStudyMinutes = p[Keys.POMODORO_STUDY_MIN] ?: 25,
            shortBreakMinutes = p[Keys.SHORT_BREAK_MIN] ?: 5,
            longBreakMinutes = p[Keys.LONG_BREAK_MIN] ?: 15,
            defaultDailyGoalMinutes = p[Keys.DEFAULT_DAILY_GOAL_MIN] ?: 120,
            attendanceTargetPercent = p[Keys.ATTENDANCE_TARGET] ?: 75.0,
            gradingSystem = p[Keys.GRADING_SYSTEM] ?: "Percentage",
            weekStartDay = p[Keys.WEEK_START_DAY] ?: 1,
            focusModeEnabled = p[Keys.FOCUS_MODE] ?: false,
            isAuthenticated = p[Keys.IS_AUTHENTICATED] ?: false,
            authProvider = p[Keys.AUTH_PROVIDER] ?: "",
            authEmail = p[Keys.AUTH_EMAIL] ?: "",
            authDisplayName = p[Keys.AUTH_DISPLAY_NAME] ?: "",
            authPhotoUrl = p[Keys.AUTH_PHOTO_URL] ?: ""
        )
    }

    val noteDraftFlow: Flow<NoteDraft?> = context.studyMateDataStore.data.map { p ->
        val updatedAt = p[Keys.DRAFT_UPDATED_AT] ?: 0L
        if (updatedAt == 0L) null else NoteDraft(
            noteId = p[Keys.DRAFT_NOTE_ID] ?: 0L,
            title = p[Keys.DRAFT_TITLE] ?: "",
            content = p[Keys.DRAFT_CONTENT] ?: "",
            subjectId = p[Keys.DRAFT_SUBJECT_ID]?.takeIf { it > 0L },
            folderName = p[Keys.DRAFT_FOLDER] ?: "General",
            updatedAtMillis = updatedAt
        )
    }

    val timerStateFlow: Flow<PersistedTimerState> = context.studyMateDataStore.data.map { p ->
        PersistedTimerState(
            isRunning = p[Keys.TIMER_RUNNING] ?: false,
            isPaused = p[Keys.TIMER_PAUSED] ?: false,
            phase = p[Keys.TIMER_PHASE] ?: "STUDY",
            mode = p[Keys.TIMER_MODE] ?: "POMODORO",
            plannedMinutes = p[Keys.TIMER_PLANNED_MIN] ?: (p[Keys.POMODORO_STUDY_MIN] ?: 25),
            remainingSeconds = p[Keys.TIMER_REMAINING_SEC] ?: ((p[Keys.POMODORO_STUDY_MIN] ?: 25) * 60),
            endEpochMillis = p[Keys.TIMER_END_MILLIS] ?: 0L,
            startedAtMillis = p[Keys.TIMER_STARTED_MILLIS] ?: 0L,
            subjectId = p[Keys.TIMER_SUBJECT_ID]?.takeIf { it > 0L },
            completedPomodoros = p[Keys.TIMER_POMODORO_COUNT] ?: 0
        )
    }

    suspend fun updateThemeMode(mode: ThemeMode) {
        context.studyMateDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun updateAccentTheme(accent: AccentTheme) {
        context.studyMateDataStore.edit { it[Keys.ACCENT_THEME] = accent.name }
    }

    suspend fun updateFontSize(size: FontSizePreference) {
        context.studyMateDataStore.edit { it[Keys.FONT_SIZE] = size.name }
    }

    suspend fun updateLanguage(language: String) {
        context.studyMateDataStore.edit { it[Keys.LANGUAGE] = language }
    }

    suspend fun updateCurrency(currency: String) {
        context.studyMateDataStore.edit { it[Keys.CURRENCY] = currency }
    }

    suspend fun updateNotificationsEnabled(enabled: Boolean) {
        context.studyMateDataStore.edit { it[Keys.NOTIFICATIONS_ENABLED] = enabled }
    }

    suspend fun updateTimerDurations(studyMin: Int, shortBreakMin: Int, longBreakMin: Int) {
        context.studyMateDataStore.edit {
            it[Keys.POMODORO_STUDY_MIN] = studyMin.coerceIn(1, 180)
            it[Keys.SHORT_BREAK_MIN] = shortBreakMin.coerceIn(1, 60)
            it[Keys.LONG_BREAK_MIN] = longBreakMin.coerceIn(1, 90)
        }
    }

    suspend fun updateAcademicDefaults(
        dailyGoalMin: Int? = null,
        attendanceTarget: Double? = null,
        gradingSystem: String? = null,
        weekStartDay: Int? = null
    ) {
        context.studyMateDataStore.edit { prefs ->
            dailyGoalMin?.let { prefs[Keys.DEFAULT_DAILY_GOAL_MIN] = it.coerceIn(15, 720) }
            attendanceTarget?.let { prefs[Keys.ATTENDANCE_TARGET] = it.coerceIn(10.0, 100.0) }
            gradingSystem?.let { prefs[Keys.GRADING_SYSTEM] = it }
            weekStartDay?.let { prefs[Keys.WEEK_START_DAY] = it }
        }
    }

    suspend fun saveNoteDraft(draft: NoteDraft) {
        context.studyMateDataStore.edit {
            it[Keys.DRAFT_NOTE_ID] = draft.noteId
            it[Keys.DRAFT_TITLE] = draft.title
            it[Keys.DRAFT_CONTENT] = draft.content
            it[Keys.DRAFT_SUBJECT_ID] = draft.subjectId ?: -1L
            it[Keys.DRAFT_FOLDER] = draft.folderName
            it[Keys.DRAFT_UPDATED_AT] = draft.updatedAtMillis
        }
    }

    suspend fun clearNoteDraft() {
        context.studyMateDataStore.edit {
            it.remove(Keys.DRAFT_NOTE_ID)
            it.remove(Keys.DRAFT_TITLE)
            it.remove(Keys.DRAFT_CONTENT)
            it.remove(Keys.DRAFT_SUBJECT_ID)
            it.remove(Keys.DRAFT_FOLDER)
            it.remove(Keys.DRAFT_UPDATED_AT)
        }
    }

    suspend fun saveTimerState(state: PersistedTimerState) {
        context.studyMateDataStore.edit {
            it[Keys.TIMER_RUNNING] = state.isRunning
            it[Keys.TIMER_PAUSED] = state.isPaused
            it[Keys.TIMER_PHASE] = state.phase
            it[Keys.TIMER_MODE] = state.mode
            it[Keys.TIMER_PLANNED_MIN] = state.plannedMinutes
            it[Keys.TIMER_REMAINING_SEC] = state.remainingSeconds
            it[Keys.TIMER_END_MILLIS] = state.endEpochMillis
            it[Keys.TIMER_STARTED_MILLIS] = state.startedAtMillis
            it[Keys.TIMER_SUBJECT_ID] = state.subjectId ?: -1L
            it[Keys.TIMER_POMODORO_COUNT] = state.completedPomodoros
        }
    }

    suspend fun setAuthSession(
        provider: String,
        email: String,
        displayName: String,
        photoUrl: String?
    ) {
        context.studyMateDataStore.edit {
            it[Keys.IS_AUTHENTICATED] = true
            it[Keys.AUTH_PROVIDER] = provider
            it[Keys.AUTH_EMAIL] = email
            it[Keys.AUTH_DISPLAY_NAME] = displayName
            if (!photoUrl.isNullOrBlank()) {
                it[Keys.AUTH_PHOTO_URL] = photoUrl
            } else {
                it.remove(Keys.AUTH_PHOTO_URL)
            }
        }
    }

    suspend fun clearAuthSession() {
        context.studyMateDataStore.edit {
            it[Keys.IS_AUTHENTICATED] = false
            it.remove(Keys.AUTH_PROVIDER)
            it.remove(Keys.AUTH_EMAIL)
            it.remove(Keys.AUTH_DISPLAY_NAME)
            it.remove(Keys.AUTH_PHOTO_URL)
        }
    }

    suspend fun resetAllPreferences() {
        context.studyMateDataStore.edit { it.clear() }
    }
}
