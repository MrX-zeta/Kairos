package com.luis.kairos.core.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

data class Settings(
    val focusMinutes: Int = 25,
    val shortBreakMinutes: Int = 5,
    val longBreakMinutes: Int = 15,
    val autoStartBreaks: Boolean = true,
    val keepScreenOn: Boolean = false,
    val timerInNotification: Boolean = true,
    val notifyPhaseChange: Boolean = true,
    val sound: Boolean = true,
    val vibrate: Boolean = true,
    val examWeekNotice: Boolean = true,
    val examDayNotice: Boolean = true,
    val theme: AppTheme = AppTheme.EMBER,
    val mode: AppMode = AppMode.DARK,
    val onboardingSeen: Boolean = false,
) {
    companion object {
        val FOCUS_OPTIONS = listOf(5, 10, 25, 50)
        val SHORT_BREAK_OPTIONS = listOf(5, 10, 15)
        val LONG_BREAK_OPTIONS = listOf(15, 20, 30)
    }
}

class SettingsRepository(private val store: DataStore<Preferences>) {
    val settings: Flow<Settings> = store.data.map { it.toSettings() }.distinctUntilChanged()

    suspend fun update(change: (Settings) -> Settings) {
        store.edit { prefs ->
            val new = change(prefs.toSettings())
            prefs[FOCUS] = new.focusMinutes
            prefs[SHORT_BREAK] = new.shortBreakMinutes
            prefs[LONG_BREAK] = new.longBreakMinutes
            prefs[AUTO_START_BREAKS] = new.autoStartBreaks
            prefs[KEEP_SCREEN_ON] = new.keepScreenOn
            prefs[TIMER_IN_NOTIFICATION] = new.timerInNotification
            prefs[NOTIFY_PHASE_CHANGE] = new.notifyPhaseChange
            prefs[SOUND] = new.sound
            prefs[VIBRATE] = new.vibrate
            prefs[EXAM_WEEK_NOTICE] = new.examWeekNotice
            prefs[EXAM_DAY_NOTICE] = new.examDayNotice
            prefs[THEME] = new.theme.name
            prefs[MODE] = new.mode.name
            prefs[ONBOARDING_SEEN] = new.onboardingSeen
        }
    }

    // Un valor desconocido, por ejemplo de una copia de otra versión, vuelve al inicial.
    private fun Preferences.toSettings(): Settings {
        val default = Settings()
        return Settings(
            focusMinutes = this[FOCUS]?.takeIf { it in Settings.FOCUS_OPTIONS } ?: default.focusMinutes,
            shortBreakMinutes = this[SHORT_BREAK]?.takeIf { it in Settings.SHORT_BREAK_OPTIONS }
                ?: default.shortBreakMinutes,
            longBreakMinutes = this[LONG_BREAK]?.takeIf { it in Settings.LONG_BREAK_OPTIONS }
                ?: default.longBreakMinutes,
            autoStartBreaks = this[AUTO_START_BREAKS] ?: default.autoStartBreaks,
            keepScreenOn = this[KEEP_SCREEN_ON] ?: default.keepScreenOn,
            timerInNotification = this[TIMER_IN_NOTIFICATION] ?: default.timerInNotification,
            notifyPhaseChange = this[NOTIFY_PHASE_CHANGE] ?: default.notifyPhaseChange,
            sound = this[SOUND] ?: default.sound,
            vibrate = this[VIBRATE] ?: default.vibrate,
            examWeekNotice = this[EXAM_WEEK_NOTICE] ?: default.examWeekNotice,
            examDayNotice = this[EXAM_DAY_NOTICE] ?: default.examDayNotice,
            theme = AppTheme.entries.find { it.name == this[THEME] } ?: default.theme,
            mode = AppMode.entries.find { it.name == this[MODE] } ?: default.mode,
            onboardingSeen = this[ONBOARDING_SEEN] ?: default.onboardingSeen,
        )
    }

    companion object {
        const val FILE_NAME = "kairos_settings"

        private val FOCUS = intPreferencesKey("focus_minutes")
        private val SHORT_BREAK = intPreferencesKey("short_break_minutes")
        private val LONG_BREAK = intPreferencesKey("long_break_minutes")
        private val AUTO_START_BREAKS = booleanPreferencesKey("auto_start_breaks")
        private val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
        private val TIMER_IN_NOTIFICATION = booleanPreferencesKey("timer_in_notification")
        private val NOTIFY_PHASE_CHANGE = booleanPreferencesKey("notify_phase_change")
        private val SOUND = booleanPreferencesKey("sound")
        private val VIBRATE = booleanPreferencesKey("vibrate")
        private val EXAM_WEEK_NOTICE = booleanPreferencesKey("exam_week_notice")
        private val EXAM_DAY_NOTICE = booleanPreferencesKey("exam_day_notice")
        private val THEME = stringPreferencesKey("theme")
        private val MODE = stringPreferencesKey("mode")
        private val ONBOARDING_SEEN = booleanPreferencesKey("onboarding_seen")
    }
}
