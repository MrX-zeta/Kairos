package com.luis.kairos.core.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import com.luis.kairos.core.database.DraftDao
import java.time.Clock
import java.time.LocalDate
import java.time.LocalDateTime
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private const val SESSION = "session_"

/** Lo que «Preparar repaso» guarda de cada materia: lo que se escribió y la sesión que programó. */
class StudyRepository(
    private val drafts: DraftDao,
    private val planned: PlannedSessionRepository,
    private val store: DataStore<Preferences>,
    private val clock: Clock,
) {
    /** Las sesiones que salieron de un repaso. */
    val sessions: Flow<Set<Long>> = store.data.map { prefs ->
        prefs.asMap().filterKeys { it.name.startsWith(SESSION) }.values.map { it as Long }.toSet()
    }

    /** Lo escrito. Si ya se usó en un repaso de otro día, se empieza de nuevo. */
    suspend fun draft(subjectId: Long): String {
        val used = store.data.first()[usedKey(subjectId)]
        return if (used == null || used == LocalDate.now(clock).toEpochDay()) drafts.find(subjectId).orEmpty() else ""
    }

    /** Se guarda solo, y vacío se borra. Lo que se cambia después de un repaso cuenta como nuevo. */
    suspend fun saveDraft(subjectId: Long, text: String) {
        val new = text.take(MAX_DRAFT_LENGTH)
        if (new == drafts.find(subjectId).orEmpty()) return
        drafts.replace(subjectId, new)
        store.edit { it.remove(usedKey(subjectId)) }
    }

    /** El repaso de hoy ya lo lleva. */
    suspend fun useDraft(subjectId: Long) {
        store.edit { it[usedKey(subjectId)] = LocalDate.now(clock).toEpochDay() }
    }

    /** La sesión del último repaso, si es de hoy o de otro día que falta. */
    fun session(subjectId: Long): Flow<PlannedSession?> =
        combine(store.data, planned.observeFrom(LocalDate.now(clock))) { prefs, sessions ->
            sessions.find { it.id == prefs[sessionKey(subjectId)] && it.subject.id == subjectId }
        }

    /** Programa una sesión para [at] o mueve ahí la que ya había. Falso si esa hora ya pasó. */
    suspend fun remind(subject: Subject, at: LocalDateTime): Boolean {
        val session = session(subject.id).first() ?: PlannedSession(subject = subject, date = at.toLocalDate(), start = at.toLocalTime(), count = 1)
        val saved = planned.save(session.copy(date = at.toLocalDate(), start = at.toLocalTime(), notify = true))
        if (saved !is SaveResult.Saved) return false
        store.edit { it[sessionKey(subject.id)] = saved.id }
        return true
    }

    private fun usedKey(subjectId: Long) = longPreferencesKey("used_$subjectId")

    private fun sessionKey(subjectId: Long) = longPreferencesKey("$SESSION$subjectId")

    companion object {
        const val FILE_NAME = "kairos_study"
    }
}
