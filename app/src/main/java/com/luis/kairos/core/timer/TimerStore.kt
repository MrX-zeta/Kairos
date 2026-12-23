package com.luis.kairos.core.timer

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.luis.kairos.core.data.Phase
import kotlinx.coroutines.flow.first

/** El cronómetro en curso. No va en la copia de seguridad: en otro teléfono no significa nada. */
class TimerStore(private val store: DataStore<Preferences>) {
    /** `null` si nunca se guardó o si no se entiende lo guardado. */
    suspend fun read(): TimerState? {
        val prefs = store.data.first()
        val default = TimerState()
        return TimerState(
            phase = Phase.entries.find { it.name == prefs[PHASE] } ?: return null,
            status = TimerStatus.entries.find { it.name == prefs[STATUS] } ?: return null,
            durationMs = prefs[DURATION] ?: default.durationMs,
            session = prefs[SESSION]?.takeIf { it in 1..SESSIONS_PER_CYCLE } ?: default.session,
            subjectId = prefs[SUBJECT],
            startedAtMs = prefs[STARTED_AT] ?: default.startedAtMs,
            endsAtMs = prefs[ENDS_AT] ?: default.endsAtMs,
            pausedLeftMs = prefs[PAUSED_LEFT] ?: default.pausedLeftMs,
            bootCount = prefs[BOOT_COUNT] ?: default.bootCount,
            wallOffsetMs = prefs[WALL_OFFSET] ?: default.wallOffsetMs,
        )
    }

    suspend fun write(state: TimerState) {
        store.edit { prefs ->
            prefs[PHASE] = state.phase.name
            prefs[STATUS] = state.status.name
            prefs[DURATION] = state.durationMs
            prefs[SESSION] = state.session
            if (state.subjectId == null) prefs.remove(SUBJECT) else prefs[SUBJECT] = state.subjectId
            prefs[STARTED_AT] = state.startedAtMs
            prefs[ENDS_AT] = state.endsAtMs
            prefs[PAUSED_LEFT] = state.pausedLeftMs
            prefs[BOOT_COUNT] = state.bootCount
            prefs[WALL_OFFSET] = state.wallOffsetMs
        }
    }

    companion object {
        const val FILE_NAME = "kairos_timer"

        private val PHASE = stringPreferencesKey("phase")
        private val STATUS = stringPreferencesKey("status")
        private val DURATION = longPreferencesKey("duration_ms")
        private val SESSION = intPreferencesKey("session")
        private val SUBJECT = longPreferencesKey("subject_id")
        private val STARTED_AT = longPreferencesKey("started_at_ms")
        private val ENDS_AT = longPreferencesKey("ends_at_ms")
        private val PAUSED_LEFT = longPreferencesKey("paused_left_ms")
        private val BOOT_COUNT = intPreferencesKey("boot_count")
        private val WALL_OFFSET = longPreferencesKey("wall_offset_ms")
    }
}
