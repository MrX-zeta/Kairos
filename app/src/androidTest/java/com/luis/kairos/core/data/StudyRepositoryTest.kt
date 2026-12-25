package com.luis.kairos.core.data

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.luis.kairos.MemoryPreferences
import com.luis.kairos.MovableClock
import com.luis.kairos.core.database.KairosDatabase
import com.luis.kairos.core.notes.NoteFiles
import com.luis.kairos.core.notes.NoteRepository
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StudyRepositoryTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val database = Room.inMemoryDatabaseBuilder(context, KairosDatabase::class.java).build()
    private val today = LocalDate.of(2027, 1, 14)
    private val clock = MovableClock(today)
    private val planned = PlannedSessionRepository(database.plannedSessions(), clock)
    private val study = StudyRepository(database.drafts(), planned, MemoryPreferences(), clock)
    private val files = NoteFiles(context)
    private val notes = NoteRepository(database.notes(), database.notebooks(), files, clock)
    private val subjects = SubjectRepository(database.subjects(), clock, notes::deleteFilesOf)

    @After
    fun close() = database.close()

    private suspend fun subject(name: String = "Redes"): Subject {
        subjects.save(Subject(name = name, symbol = "Re", color = SubjectColor.BLUE))
        return subjects.subjects.first().single { it.name == name }
    }

    private fun draftCount() = database.openHelper.readableDatabase.query("SELECT COUNT(*) FROM drafts").use { it.moveToFirst(); it.getInt(0) }

    @Test
    fun al_actualizar_queda_el_borrador_mas_reciente_de_cada_materia() = runBlocking {
        val (first, second) = listOf(subject("Redes"), subject("Bases"))
        val writer = database.openHelper.writableDatabase
        writer.execSQL("INSERT INTO exams (id, subject_id, date, remind_week, remind_day, created_at) VALUES (1, ${first.id}, ${today.toEpochDay() + 9}, 1, 1, 0)")
        writer.execSQL("INSERT INTO drafts (subject_id, exam_id, date, text) VALUES (${first.id}, 1, NULL, 'del examen')")
        writer.execSQL("INSERT INTO drafts (subject_id, exam_id, date, text) VALUES (${first.id}, NULL, ${today.toEpochDay()}, 'de la clase')")
        writer.execSQL("INSERT INTO drafts (subject_id, exam_id, date, text) VALUES (${second.id}, NULL, NULL, 'de bases')")
        assertEquals(listOf("de la clase", "de bases"), listOf(first, second).map { study.draft(it.id) })

        // Al escribir, queda uno solo; el de otra materia no se toca.
        study.saveDraft(first.id, "x".repeat(MAX_DRAFT_LENGTH + 5))
        assertEquals(MAX_DRAFT_LENGTH, study.draft(first.id).length)
        assertEquals(2, draftCount())
        study.saveDraft(first.id, " ")
        assertEquals(1, draftCount())
        subjects.delete(second.id)
        study.saveDraft(second.id, "nada")
        assertEquals(0, draftCount())
    }

    @Test
    fun un_borrador_usado_sigue_ese_dia_y_otro_dia_se_empieza_de_nuevo() = runBlocking {
        val id = subject().id
        study.saveDraft(id, "memoria RAM ni idea")
        study.useDraft(id)
        assertEquals("memoria RAM ni idea", study.draft(id))
        clock.set(today.plusDays(1))
        assertEquals("", study.draft(id))

        // Lo que se cambia después de usarlo ya es de otro repaso.
        study.saveDraft(id, "nuevo")
        study.useDraft(id)
        study.saveDraft(id, "nuevo y más")
        clock.set(today.plusDays(5))
        assertEquals("nuevo y más", study.draft(id))
    }

    @Test
    fun el_siguiente_repaso_mueve_la_sesion_que_programo() = runBlocking {
        val (first, second) = listOf(subject("Redes"), subject("Bases"))
        val others = PlannedSession(subject = first, date = today, start = today.atTime(20, 0).toLocalTime(), count = 3)
        planned.save(others)
        assertTrue(study.remind(first, today.atTime(18, 0)))
        assertTrue(study.remind(second, today.atTime(19, 0)))
        val created = checkNotNull(study.session(first.id).first())
        assertEquals(1 to true, created.count to created.notify)

        assertTrue(study.remind(first, today.plusDays(1).atTime(7, 0)))
        assertEquals(created.copy(date = today.plusDays(1), start = today.atTime(7, 0).toLocalTime()), study.session(first.id).first())
        assertEquals(3, planned.observeFrom(today).first().size)
        assertEquals(setOf(created.id, checkNotNull(study.session(second.id).first()).id), study.sessions.first())

        // Una hora que ya pasó no se guarda, y una que se borró o ya fue da lugar a otra.
        assertFalse(study.remind(first, today.atTime(8, 0)))
        planned.delete(created.id)
        assertEquals(null, study.session(first.id).first())
        assertTrue(study.remind(first, today.atTime(18, 0)))
        clock.set(today.plusDays(1))
        assertTrue(study.remind(first, today.plusDays(1).atTime(18, 0)))
        assertEquals(listOf(today.plusDays(1)), planned.observeFrom(today.plusDays(1)).first().map { it.date })
        assertEquals(4, planned.observeFrom(today).first().size)
    }

    @Test
    fun solo_se_guarda_otro_plan_si_algo_cambio_ese_dia() = runBlocking {
        val id = subject().id
        suspend fun plans() = database.notes().all()
        notes.savePlan(id, "Mi plan · 9:00", "a\n\nb\n")
        notes.savePlan(id, "Mi plan · 9:05", "a\n\nb\n")
        assertEquals(listOf("Mi plan · 9:00"), plans().map { it.name })
        assertEquals("# Mi plan · 9:00\n\na\n\nb\n", files.file(plans().single().file).readText())

        // El que no alcanzó a salir se reemplaza; el que ya está en el cuaderno se queda.
        notes.savePlan(id, "Mi plan · 9:10", "a\n\nc\n")
        assertEquals(listOf("Mi plan · 9:10"), plans().map { it.name })
        database.notes().update(plans().single().copy(upload = UploadState.READY))
        notes.savePlan(id, "Mi plan · 9:15", "a\n\nc\n")
        notes.savePlan(id, "Mi plan · 9:20", "a\n\nd\n")
        assertEquals(listOf("Mi plan · 9:10", "Mi plan · 9:20"), plans().map { it.name })

        // Falló: se vuelve a intentar el mismo. Otro día, aunque diga lo mismo, es otro.
        database.notes().update(plans().last().copy(upload = UploadState.FAILED))
        notes.savePlan(id, "Mi plan · 9:25", "a\n\nd\n")
        assertEquals(UploadState.WAITING, checkNotNull(notes.plan(id).first()).upload)
        database.notes().update(plans().last().copy(upload = UploadState.READY))
        clock.set(today.plusDays(1))
        notes.savePlan(id, "Mi plan · mañana", "a\n\nd\n")
        assertEquals(3, plans().size)

        // No son apuntes: ni se ven ni se cuentan, y se borran con su materia.
        assertEquals(emptyList<Note>(), notes.notes(id).first())
        assertEquals(emptyList<NoteCount>(), notes.counts().first())
        val saved = plans().map { files.file(it.file) }
        subjects.delete(id)
        assertTrue(saved.none { it.exists() })
    }
}
