package com.luis.kairos.core.reminders

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import java.time.Instant
import kotlinx.coroutines.flow.first

/** Hasta qué momento se atendieron los avisos, y las [Reminder.key] de los que ya tocaron. */
data class Attended(val until: Instant, val keys: Set<String>)

/** No va en la copia de seguridad: en otro teléfono, los avisos de antes ya no tocan. */
class ReminderStore(private val store: DataStore<Preferences>) {
    /** `null` si nunca se guardó. */
    suspend fun read(): Attended? {
        val prefs = store.data.first()
        return Attended(Instant.ofEpochMilli(prefs[UNTIL] ?: return null), prefs[KEYS].orEmpty())
    }

    suspend fun write(attended: Attended) {
        store.edit { prefs ->
            prefs[UNTIL] = attended.until.toEpochMilli()
            prefs[KEYS] = attended.keys
        }
    }

    companion object {
        const val FILE_NAME = "kairos_reminders"

        private val UNTIL = longPreferencesKey("attended_until_ms")
        private val KEYS = stringSetPreferencesKey("attended_keys")
    }
}
