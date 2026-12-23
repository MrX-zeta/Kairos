package com.luis.kairos.core.classroom

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import java.time.Duration
import java.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** DataStore guarda su nombre: no se renombran. */
enum class ClassroomStatus {
    DISCONNECTED,
    CONNECTED,

    /** Google ya no acepta el permiso: hay que volver a entrar. */
    RECONNECT,

    /** La escuela no permite conectar la app. */
    BLOCKED,
}

data class ClassroomState(
    val status: ClassroomStatus = ClassroomStatus.DISCONNECTED,
    val authorizedAt: Instant? = null,
    /** La última revisión que terminó. */
    val checkedAt: Instant? = null,
    val detectExams: Boolean = true,
) {
    /** Cuándo toca volver a entrar. */
    val expiresAt: Instant? get() = authorizedAt?.plus(AUTHORIZATION_LENGTH)
}

/** Lo que Google da a una app que no ha verificado. */
private val AUTHORIZATION_LENGTH = Duration.ofDays(7)

/** No va en la copia de seguridad: en otro teléfono hay que volver a conectar. Tampoco guarda tokens. */
class ClassroomStore(private val store: DataStore<Preferences>) {
    val state: Flow<ClassroomState> = store.data.map { it.toState() }.distinctUntilChanged()

    suspend fun update(change: (ClassroomState) -> ClassroomState) {
        store.edit { prefs ->
            val new = change(prefs.toState())
            prefs[STATUS] = new.status.name
            prefs[AUTHORIZED_AT] = new.authorizedAt?.toEpochMilli() ?: 0
            prefs[CHECKED_AT] = new.checkedAt?.toEpochMilli() ?: 0
            prefs[DETECT_EXAMS] = new.detectExams
        }
    }

    private fun Preferences.toState() = ClassroomState(
        status = ClassroomStatus.entries.find { it.name == this[STATUS] } ?: ClassroomStatus.DISCONNECTED,
        authorizedAt = instant(AUTHORIZED_AT),
        checkedAt = instant(CHECKED_AT),
        detectExams = this[DETECT_EXAMS] ?: true,
    )

    private fun Preferences.instant(key: Preferences.Key<Long>) = this[key]?.takeIf { it > 0 }?.let(Instant::ofEpochMilli)

    companion object {
        const val FILE_NAME = "kairos_classroom"

        private val STATUS = stringPreferencesKey("status")
        private val AUTHORIZED_AT = longPreferencesKey("authorized_at_ms")
        private val CHECKED_AT = longPreferencesKey("checked_at_ms")
        private val DETECT_EXAMS = booleanPreferencesKey("detect_exams")
    }
}
