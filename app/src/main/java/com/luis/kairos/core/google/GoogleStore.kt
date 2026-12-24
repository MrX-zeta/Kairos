package com.luis.kairos.core.google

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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/** DataStore guarda su nombre: no se renombran. */
enum class GoogleStatus {
    DISCONNECTED,
    CONNECTED,

    /** Google ya no acepta el permiso: hay que volver a entrar. */
    RECONNECT,

    /** La escuela no permite conectar la app. Solo Classroom. */
    BLOCKED,
}

/** Classroom y los cuadernos tienen cada uno el suyo, con su propia cuenta. */
data class GoogleState(
    val status: GoogleStatus = GoogleStatus.DISCONNECTED,
    /** Nula en las conexiones hechas antes de recordarla. */
    val account: String? = null,
    val authorizedAt: Instant? = null,
    /** La última revisión de Classroom que terminó. */
    val checkedAt: Instant? = null,
    val detectExams: Boolean = true,
    /** Los apuntes esperan al wifi. */
    val wifiOnly: Boolean = false,
) {
    /** Cuándo toca volver a entrar. */
    val expiresAt: Instant? get() = authorizedAt?.plus(AUTHORIZATION_LENGTH)
}

/** Lo que Google da a una app que no ha verificado. */
private val AUTHORIZATION_LENGTH = Duration.ofDays(7)

/** No va en la copia de seguridad: en otro teléfono hay que volver a conectar. Tampoco guarda tokens. */
class GoogleStore(private val store: DataStore<Preferences>) {
    val state: Flow<GoogleState> = store.data.map { it.toState() }.distinctUntilChanged()

    /** Si aquí se usa esa cuenta. Cuando de alguna no se sabe cuál es, se cuenta como la misma. */
    suspend fun uses(account: String?): Boolean = state.first().let {
        it.status != GoogleStatus.DISCONNECTED && (account == null || it.account == null || it.account == account)
    }

    suspend fun update(change: (GoogleState) -> GoogleState) {
        store.edit { prefs ->
            val new = change(prefs.toState())
            prefs[STATUS] = new.status.name
            prefs[AUTHORIZED_AT] = new.authorizedAt?.toEpochMilli() ?: 0
            prefs[CHECKED_AT] = new.checkedAt?.toEpochMilli() ?: 0
            prefs[DETECT_EXAMS] = new.detectExams
            prefs[WIFI_ONLY] = new.wifiOnly
            if (new.account == null) prefs -= ACCOUNT else prefs[ACCOUNT] = new.account
        }
    }

    private fun Preferences.toState() = GoogleState(
        status = GoogleStatus.entries.find { it.name == this[STATUS] } ?: GoogleStatus.DISCONNECTED,
        authorizedAt = instant(AUTHORIZED_AT),
        checkedAt = instant(CHECKED_AT),
        detectExams = this[DETECT_EXAMS] ?: true,
        account = this[ACCOUNT],
        wifiOnly = this[WIFI_ONLY] ?: false,
    )

    private fun Preferences.instant(key: Preferences.Key<Long>) = this[key]?.takeIf { it > 0 }?.let(Instant::ofEpochMilli)

    companion object {
        const val CLASSROOM_FILE = "kairos_classroom"
        const val NOTEBOOK_FILE = "kairos_notebook"

        private val STATUS = stringPreferencesKey("status")
        private val AUTHORIZED_AT = longPreferencesKey("authorized_at_ms")
        private val CHECKED_AT = longPreferencesKey("checked_at_ms")
        private val DETECT_EXAMS = booleanPreferencesKey("detect_exams")
        private val ACCOUNT = stringPreferencesKey("account")
        private val WIFI_ONLY = booleanPreferencesKey("wifi_only")
    }
}
