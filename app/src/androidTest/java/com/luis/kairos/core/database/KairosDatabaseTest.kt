package com.luis.kairos.core.database

import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.luis.kairos.core.data.ClassTime
import com.luis.kairos.core.data.DayStats
import com.luis.kairos.core.data.DraftRepository
import com.luis.kairos.core.data.Exam
import com.luis.kairos.core.data.ExamRepository
import com.luis.kairos.core.data.MAX_DRAFT_LENGTH
import com.luis.kairos.core.data.NoteCount
import com.luis.kairos.core.data.NoteKind
import com.luis.kairos.core.data.NoteType
import com.luis.kairos.core.data.Phase
import com.luis.kairos.core.data.PlannedSession
import com.luis.kairos.core.data.PlannedSessionRepository
import com.luis.kairos.core.data.SaveResult
import com.luis.kairos.core.data.SearchRepository
import com.luis.kairos.core.data.SearchResult
import com.luis.kairos.core.data.SessionLogRepository
import com.luis.kairos.core.data.SessionRecord
import com.luis.kairos.core.data.Subject
import com.luis.kairos.core.data.SubjectColor
import com.luis.kairos.core.data.SubjectFocus
import com.luis.kairos.core.data.SubjectOverview
import com.luis.kairos.core.data.SubjectRepository
import com.luis.kairos.core.data.UploadState
import java.time.Clock
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class KairosDatabaseTest {
    private val clock = Clock.fixed(Instant.parse("2026-12-23T15:30:00Z"), ZoneId.of("America/Mexico_City"))
    private val today = LocalDate.now(clock)
    private val database = Room.inMemoryDatabaseBuilder(
        InstrumentationRegistry.getInstrumentation().targetContext,
        KairosDatabase::class.java,
    ).build()
    private val subjects = SubjectRepository(database.subjects(), clock)
    private val exams = ExamRepository(database.exams(), clock)
    private val planned = PlannedSessionRepository(database.plannedSessions(), clock)
    private val log = SessionLogRepository(database.sessionLog(), clock)

    private val networks = Subject(
        name = "Redes",
        symbol = "Re",
        color = SubjectColor.TURQUOISE,
        teacher = "Mtra. Ríos",
        classTimes = listOf(
            ClassTime(DayOfWeek.MONDAY, LocalTime.of(7, 0), LocalTime.of(9, 0)),
            ClassTime(DayOfWeek.WEDNESDAY, LocalTime.of(7, 0), LocalTime.of(9, 0)),
        ),
    )

    @After
    fun close() = database.close()

    private suspend fun saveSubject(subject: Subject = networks): Subject {
        val id = (subjects.save(subject) as SaveResult.Saved).id
        return subjects.subjects.first().first { it.id == id }
    }

    @Test
    fun editar_una_materia_cambia_su_horario_y_conserva_sus_examenes() = runBlocking {
        val saved = saveSubject()
        assertEquals(networks.copy(id = saved.id), saved)
        exams.save(Exam(subject = saved, date = today.plusDays(6), start = LocalTime.of(9, 0)))

        val edited = saved.copy(name = "Redes II", classTimes = saved.classTimes.take(1))
        assertEquals(SaveResult.Saved(saved.id), subjects.save(edited))

        assertEquals(listOf(edited), subjects.subjects.first())
        assertEquals(listOf(edited), exams.exams.first().map { it.subject })
    }

    @Test
    fun borrar_una_materia_se_lleva_lo_suyo_y_deja_el_historial_sin_materia() = runBlocking {
        val saved = saveSubject()
        exams.save(Exam(subject = saved, date = today))
        planned.save(PlannedSession(subject = saved, date = today, start = LocalTime.of(18, 0), count = 4))
        log.record(record(saved.id))

        subjects.delete(saved.id)

        assertTrue(subjects.subjects.first().isEmpty())
        assertTrue(exams.exams.first().isEmpty())
        assertTrue(planned.observeFrom(today).first().isEmpty())
        assertEquals(0, count("class_times"))
        assertEquals(1, count("session_log WHERE subject_id IS NULL"))
    }

    @Test
    fun los_apuntes_se_cuentan_por_materia_y_se_sabe_si_hay_temario() = runBlocking {
        val (first, second, empty) = List(3) { saveSubject(networks.copy(name = "Redes $it")).id }
        val kinds = listOf(first to NoteKind.CLASS, first to NoteKind.SYLLABUS, second to NoteKind.CLASS)
        database.notes().insert(
            kinds.mapIndexed { index, (id, kind) -> NoteEntity(0, id, kind, today.toEpochDay(), "$index", NoteType.PHOTO, null, UploadState.READY, createdAt = 0) },
        )
        val counts = database.notes().observeCounts().first()
        assertEquals(listOf(NoteCount(first, 2, true), NoteCount(second, 1, false)), counts.sortedBy { it.subjectId })
        assertTrue(counts.none { it.subjectId == empty })
    }

    @Test
    fun una_fase_se_registra_una_sola_vez_en_el_dia_local_en_que_empezo() = runBlocking {
        repeat(2) { log.record(record(null)) }
        log.record(record(null).copy(phase = Phase.SHORT_BREAK))
        assertEquals(2, count("session_log"))
        // 04:50 UTC del 24 todavía es 23 en Ciudad de México.
        assertEquals(2, count("session_log WHERE local_date = ${today.toEpochDay()}"))
    }

    @Test
    fun una_fase_de_una_materia_ya_borrada_se_registra_sin_materia() = runBlocking {
        val saved = saveSubject()
        subjects.delete(saved.id)
        log.record(record(saved.id))
        assertEquals(1, count("session_log WHERE subject_id IS NULL"))
    }

    @Test
    fun un_curso_de_classroom_no_se_repite() {
        // Con SQL y no con el DAO: @Upsert convierte el choque en una actualización y ocultaría el índice.
        val insert = "INSERT INTO subjects (name, symbol, color, classroom_course_id, created_at) " +
            "VALUES ('Redes', 'Re', 'BLUE', 'c1', 0)"
        database.openHelper.writableDatabase.execSQL(insert)
        assertThrows(SQLiteConstraintException::class.java) { database.openHelper.writableDatabase.execSQL(insert) }
        assertEquals(1, count("subjects"))
    }

    @Test
    fun los_examenes_van_por_fecha_y_archivar_los_oculta_hasta_deshacer() = runBlocking {
        val saved = saveSubject()
        val far = (exams.save(Exam(subject = saved, date = today.plusDays(15))) as SaveResult.Saved).id
        val near = (exams.save(Exam(subject = saved, date = today.plusDays(6))) as SaveResult.Saved).id
        assertEquals(listOf(near, far), exams.exams.first().map { it.id })

        exams.setArchived(near, true)
        assertEquals(listOf(far), exams.exams.first().map { it.id })
        exams.setArchived(near, false)
        assertEquals(listOf(near, far), exams.exams.first().map { it.id })
    }

    @Test
    fun cada_materia_lleva_su_estudio_y_su_examen_mas_cercano() = runBlocking {
        val near = saveSubject()
        val quiet = saveSubject(networks.copy(name = "Álgebra", symbol = "Al"))
        val start = record(near.id).startedAt
        log.record(record(near.id))
        // Saltada: suma tiempo pero no sesión. El descanso y lo de otra materia no cuentan.
        log.record(record(near.id).copy(startedAt = start.plusSeconds(1), activeMs = 600_000, completed = false))
        log.record(record(near.id).copy(phase = Phase.SHORT_BREAK))
        log.record(record(null).copy(startedAt = start.plusSeconds(2)))

        exams.save(Exam(subject = near, date = today.plusDays(15)))
        exams.save(Exam(subject = near, date = today, start = LocalTime.of(7, 0)))
        val archived = (exams.save(Exam(subject = quiet, date = today.plusDays(3))) as SaveResult.Saved).id
        exams.setArchived(archived, true)
        // Ya pasó: no se puede guardar por el repositorio, solo quedar así con los días.
        database.exams().upsert(
            ExamEntity(
                subjectId = quiet.id, date = today.minusDays(1).toEpochDay(), startMinute = null,
                remindWeek = true, remindDay = true, archivedAt = null, createdAt = 0,
            ),
        )

        assertEquals(
            listOf(
                SubjectOverview(near, sessions = 1, focusMs = 2_100_000, examInDays = 0),
                SubjectOverview(quiet, sessions = 0, focusMs = 0, examInDays = null),
            ),
            subjects.overviews().first(),
        )
    }

    @Test
    fun el_mes_toma_solo_sus_dias_y_conserva_lo_de_una_materia_borrada() = runBlocking {
        val month = YearMonth.from(today)
        assertNull(log.firstMonth.first())
        val saved = saveSubject()
        val deleted = saveSubject(networks.copy(name = "Álgebra", symbol = "Al"))
        val start = record(null).startedAt
        log.record(record(saved.id))
        log.record(record(deleted.id).copy(startedAt = start.plusSeconds(1), activeMs = 600_000, completed = false))
        log.record(record(null).copy(startedAt = start.plusSeconds(2), phase = Phase.SHORT_BREAK, activeMs = 300_000))
        // Los bordes: 30 de noviembre, 1 y 31 de diciembre, y 1 de enero.
        listOf(month.atDay(1).minusDays(1), month.atDay(1), month.atEndOfMonth(), month.atEndOfMonth().plusDays(1))
            .forEach { log.record(record(saved.id).copy(startedAt = it.atTime(12, 0).atZone(clock.zone).toInstant())) }
        subjects.delete(deleted.id)

        val stats = log.month(month).first()
        assertEquals(setOf(month.atDay(1), today, month.atEndOfMonth()), stats.days.keys)
        assertEquals(DayStats(sessions = 1, focusMs = 2_100_000), stats.days[today])
        assertEquals(300_000L, stats.restMs)
        assertEquals(listOf(SubjectFocus(saved, 4_500_000), SubjectFocus(null, 600_000)), stats.bySubject)
        assertEquals(month.minusMonths(1), log.firstMonth.first())
    }

    @Test
    fun los_proximos_examenes_dejan_fuera_lo_pasado_y_lo_archivado() = runBlocking {
        val saved = saveSubject()
        val noHour = (exams.save(Exam(subject = saved, date = today)) as SaveResult.Saved).id
        val early = (exams.save(Exam(subject = saved, date = today, start = LocalTime.of(7, 0))) as SaveResult.Saved).id
        val archived = (exams.save(Exam(subject = saved, date = today.plusDays(3))) as SaveResult.Saved).id
        exams.setArchived(archived, true)
        database.exams().upsert(
            ExamEntity(
                subjectId = saved.id, date = today.minusDays(1).toEpochDay(), startMinute = null,
                remindWeek = true, remindDay = true, archivedAt = null, createdAt = 0,
            ),
        )
        assertEquals(listOf(early to 0, noHour to 0), exams.upcoming().first().map { it.exam.id to it.daysLeft })
    }

    @Test
    fun una_sugerencia_se_ve_hasta_decidirla_y_no_si_ya_hay_examen_ese_dia() = runBlocking {
        val saved = saveSubject()
        val dao = database.suggestions()
        suspend fun pending() = dao.observePending(today.toEpochDay()).first().map { it.suggestion.announcementId }
        suspend fun suggest(id: String, days: Long) = dao.upsert(
            ExamSuggestionEntity(id, saved.id, today.plusDays(days).toEpochDay(), "examen", SuggestionStatus.PENDING, today.toEpochDay(), 0),
        )
        suggest("lejos", 9)
        suggest("cerca", 3)
        suggest("pasado", -1)
        assertEquals(listOf("cerca", "lejos"), pending())

        exams.save(Exam(subject = saved, date = today.plusDays(3)))
        assertEquals(listOf("lejos"), pending())
        assertEquals("lejos", dao.findPending("lejos")?.suggestion?.announcementId)
        assertTrue(dao.isPending(saved.id, today.plusDays(9).toEpochDay()))
        // Uno ya tiene examen y el otro todavía no se decide.
        fun settled(days: Long) = runBlocking { dao.isSettled(saved.id, today.plusDays(days).toEpochDay()) }
        assertEquals(listOf(true, false), listOf(settled(3), settled(9)))

        suggest("repetido", 9)
        dao.decide(saved.id, today.plusDays(9).toEpochDay(), SuggestionStatus.DISMISSED)
        assertEquals(emptyList<String>(), pending())
        assertTrue(settled(9))
        assertNull(dao.findPending("lejos"))
        assertNull(dao.find("lejos")?.excerpt)

        // Las decididas se quedan, para no volver a proponerlas.
        dao.deletePending()
        assertEquals(2, count("exam_suggestions"))
        subjects.delete(saved.id)
        assertEquals(0, count("exam_suggestions"))
    }

    @Test
    fun las_busquedas_recientes_se_guardan_sin_repetir_y_con_tope() = runBlocking {
        var now = 0L
        val ticking = object : Clock() {
            override fun instant(): Instant = Instant.ofEpochMilli(++now)
            override fun getZone(): ZoneId = clock.zone
            override fun withZone(zone: ZoneId): Clock = error("no se usa")
        }
        val search = SearchRepository(subjects.subjects, exams.upcoming(), database.searchRecents(), ticking) { it }
        (1..9).forEach { search.remember("Tema $it") }
        search.remember("TEMA 5")
        val expected = listOf("TEMA 5", "Tema 9", "Tema 8", "Tema 7", "Tema 6", "Tema 4", "Tema 3", "Tema 2")
        assertEquals(expected, search.recents.first())

        search.forget("Tema 9")
        assertEquals(7, search.recents.first().size)
        search.clearRecents()
        assertTrue(search.recents.first().isEmpty())
    }

    @Test
    fun la_busqueda_encuentra_la_materia_y_su_examen() = runBlocking {
        val saved = saveSubject()
        exams.save(Exam(subject = saved, date = today.plusDays(6)))
        val search = SearchRepository(subjects.subjects, exams.upcoming(), database.searchRecents(), clock) { it }
        assertEquals(
            listOf(SearchResult.OfSubject(saved), SearchResult.OfExam(exams.upcoming().first().single(), "Redes")),
            search.search("redes").first(),
        )
        assertEquals(listOf(SearchResult.OfSubject(saved)), search.search("rios").first())
    }

    @Test
    fun importar_cursos_crea_enlaza_y_suelta_sin_borrar_materias() = runBlocking {
        val saved = saveSubject()
        val math = Subject(name = "Cálculo", symbol = "Ca", color = SubjectColor.BLUE)
        assertTrue(subjects.importCourses(listOf("c1", "c2"), mapOf("c1" to saved, "c2" to math)))
        val mathId = subjects.subjects.first().single { it.name == "Cálculo" }.id
        assertEquals(mapOf("c1" to saved.id, "c2" to mathId), subjects.courseLinks.first())
        // Enlazar no toca nada más de la materia.
        assertEquals(saved, subjects.subjects.first().single { it.id == saved.id })

        // Se cruzan, y un curso que no se mostró conserva su enlace.
        assertTrue(subjects.importCourses(listOf("c1"), mapOf("c1" to saved)))
        assertEquals(mapOf("c1" to saved.id, "c2" to mathId), subjects.courseLinks.first())
        val both = subjects.subjects.first().associateBy { it.id }
        assertTrue(subjects.importCourses(listOf("c1", "c2"), mapOf("c1" to both.getValue(mathId), "c2" to saved)))
        assertEquals(mapOf("c1" to mathId, "c2" to saved.id), subjects.courseLinks.first())

        assertTrue(subjects.importCourses(listOf("c1", "c2"), emptyMap()))
        assertEquals(emptyMap<String, Long>(), subjects.courseLinks.first())
        assertEquals(2, subjects.subjects.first().size)
    }

    @Test
    fun si_una_materia_no_sirve_no_se_importa_ninguna() = runBlocking {
        val saved = saveSubject()
        val good = Subject(name = "Cálculo", symbol = "Ca", color = SubjectColor.BLUE)
        listOf(good.copy(name = "calculo"), saved.copy(id = 0), good.copy(name = "")).forEach { bad ->
            assertFalse(subjects.importCourses(listOf("c1", "c2"), mapOf("c1" to good, "c2" to bad)))
        }
        assertFalse(subjects.importCourses(listOf("c1", "c2"), mapOf("c1" to saved, "c2" to saved)))
        assertEquals(listOf(saved), subjects.subjects.first())
        assertEquals(emptyMap<String, Long>(), subjects.courseLinks.first())
    }

    @Test
    fun lo_escrito_se_guarda_por_clase_y_por_examen_y_vacio_se_borra() = runBlocking {
        val subject = saveSubject()
        val drafts = DraftRepository(database.drafts())
        drafts.saveOfClass(subject.id, today, "a")
        drafts.saveOfClass(subject.id, today, "ab")
        drafts.saveOfClass(subject.id, today.plusDays(1), "otra clase")
        drafts.saveOfExam(subject.id, null, "antes de la fecha")
        assertEquals("ab", drafts.ofClass(subject.id, today))
        assertEquals(3, count("drafts"))

        // Al registrar el examen, lo que se había escrito es suyo.
        val exam = (exams.save(Exam(subject = subject, date = today.plusDays(9))) as SaveResult.Saved).id
        assertEquals("antes de la fecha", drafts.ofExam(subject.id, exam))
        drafts.saveOfExam(subject.id, exam, "x".repeat(MAX_DRAFT_LENGTH + 5))
        assertEquals("", drafts.ofExam(subject.id, null))
        assertEquals(MAX_DRAFT_LENGTH, drafts.ofExam(subject.id, exam).length)

        // Borrar un examen se lleva lo suyo; vaciar, también.
        exams.delete(exam)
        drafts.saveOfClass(subject.id, today, " ")
        assertEquals(1, count("drafts"))
    }

    @Test
    fun deshacer_un_examen_no_pierde_lo_escrito() = runBlocking {
        val subject = saveSubject()
        val drafts = DraftRepository(database.drafts())
        val exam = (exams.save(Exam(subject = subject, date = today.plusDays(9))) as SaveResult.Saved).id
        drafts.saveOfExam(subject.id, exam, "memoria RAM ni idea")
        exams.undoAdd(exam)
        assertEquals("memoria RAM ni idea", drafts.ofExam(subject.id, null))
        // Se deshizo mientras se guardaba, y la materia se borró.
        drafts.saveOfExam(subject.id, exam, "algo más")
        assertEquals("algo más", drafts.ofExam(subject.id, null))
        subjects.delete(subject.id)
        drafts.saveOfExam(subject.id, null, "nada")
        assertEquals(0, count("drafts"))
    }

    private fun record(subjectId: Long?) = SessionRecord(
        subjectId = subjectId,
        phase = Phase.FOCUS,
        startedAt = Instant.parse("2026-12-24T04:50:00Z"),
        endedAt = Instant.parse("2026-12-24T05:15:00Z"),
        plannedMs = 1_500_000,
        activeMs = 1_500_000,
        completed = true,
    )

    private fun count(from: String): Int =
        database.openHelper.readableDatabase.query("SELECT COUNT(*) FROM $from").use {
            it.moveToFirst()
            it.getInt(0)
        }
}
