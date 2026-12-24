package com.luis.kairos.feature.notes

import com.luis.kairos.core.data.ClassTime
import com.luis.kairos.core.data.Subject
import com.luis.kairos.core.data.SubjectColor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.DayOfWeek
import java.time.DayOfWeek.MONDAY
import java.time.DayOfWeek.THURSDAY
import java.time.DayOfWeek.TUESDAY
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

class NewNotesUiStateTest {
    private val networks = subject(1, MONDAY to 9, THURSDAY to 9)
    private val forensics = subject(2, TUESDAY to 10, THURSDAY to 10)
    private val ethics = subject(3)
    private val thursday = LocalDate.of(2027, 1, 14)

    @Test
    fun de_otra_app_propone_la_clase_en_curso_o_la_ultima() {
        assertProposed(networks, thursday, thursday.atTime(9, 30))
        assertProposed(forensics, thursday, thursday.atTime(10, 0))
        assertProposed(forensics, thursday, thursday.atTime(18, 0))
        // Antes de la primera clase del jueves, la última fue el martes.
        assertProposed(forensics, thursday.minusDays(2), thursday.atTime(8, 0))
        // El lunes temprano, la del jueves pasado.
        assertProposed(forensics, thursday, thursday.plusDays(4).atTime(7, 0))
    }

    @Test
    fun con_la_materia_elegida_propone_su_ultima_clase() {
        val subjects = listOf(networks, forensics, ethics)
        val now = thursday.plusDays(1).atTime(12, 0)
        assertEquals(thursday, newNotesUiState(NewNotesForm(networks.id), subjects, now).date)
        assertEquals(now.toLocalDate(), newNotesUiState(NewNotesForm(ethics.id), subjects, now).date)
        assertEquals(thursday.minusDays(7), newNotesUiState(NewNotesForm(networks.id, thursday.minusDays(7)), subjects, now).date)
    }

    @Test
    fun sin_horario_solo_se_elige_sola_la_unica_materia() {
        val now = thursday.atTime(12, 0)
        assertEquals(ethics, newNotesUiState(NewNotesForm(), listOf(ethics), now).subject)
        assertNull(newNotesUiState(NewNotesForm(), listOf(ethics, subject(4)), now).subject)
        assertNull(newNotesUiState(NewNotesForm(), emptyList(), now).subject)
    }

    private fun assertProposed(subject: Subject, date: LocalDate, now: LocalDateTime) {
        val state = newNotesUiState(NewNotesForm(), listOf(networks, forensics, ethics), now)
        assertEquals(subject to date, state.subject to state.date)
    }

    private fun subject(id: Long, vararg classes: Pair<DayOfWeek, Int>) = Subject(
        id,
        "Materia $id",
        "M",
        SubjectColor.BLUE,
        classTimes = classes.map { (day, hour) -> ClassTime(day, LocalTime.of(hour, 0), LocalTime.of(hour + 1, 0)) },
    )
}
