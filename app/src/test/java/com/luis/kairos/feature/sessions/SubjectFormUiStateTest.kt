package com.luis.kairos.feature.sessions

import com.luis.kairos.core.data.ClassTime
import com.luis.kairos.core.data.InputError
import com.luis.kairos.core.data.Subject
import com.luis.kairos.core.data.SubjectColor
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.ObjectInputStream
import java.io.ObjectOutputStream
import java.time.DayOfWeek.FRIDAY
import java.time.DayOfWeek.MONDAY
import java.time.DayOfWeek.TUESDAY
import java.time.DayOfWeek.WEDNESDAY
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SubjectFormUiStateTest {
    private val seven = LocalTime.of(7, 0)
    private val nine = LocalTime.of(9, 0)

    private val redes = Subject(
        id = 5,
        name = "Redes",
        symbol = "Rd",
        color = SubjectColor.PINK,
        teacher = "Mtro. Iván Cruz",
        classTimes = listOf(ClassTime(MONDAY, seven, nine), ClassTime(WEDNESDAY, nine, LocalTime.of(11, 0))),
    )
    private fun new(form: SubjectForm?, saved: List<Subject> = emptyList()) = subjectFormUiState(form, id = 0, saved)

    /** Lo que queda después de cambiar [redes] como lo haría la pantalla. */
    private fun edit(saved: List<Subject> = listOf(redes), change: SubjectForm.() -> SubjectForm) =
        subjectFormUiState(subjectFormUiState(null, redes.id, saved).form.change(), redes.id, saved)

    private fun hours(start: Int, end: Int) = ClassHours(LocalTime.of(start, 0), LocalTime.of(end, 0))

    /** Los errores de un lunes con estas clases. */
    private fun mondayErrors(vararg classes: ClassHours) =
        new(SubjectForm("Redes", days = setOf(MONDAY)).with(MONDAY, classes.toList())).hourErrors.getValue(MONDAY)

    @Test
    fun `el color y el símbolo siguen al nombre mientras se escribe`() {
        val first = new(SubjectForm("Redes"))
        assertEquals(SubjectColor.TURQUOISE to "Re", first.subject.color to first.subject.symbol)
        val second = new(first.form.copy(name = "Administración de servidores"))
        assertEquals(SubjectColor.GREEN to "As", second.subject.color to second.subject.symbol)
        assertEquals("servidores", second.keyword)
    }

    @Test
    fun `al elegir un color o un símbolo, el nombre ya no los cambia`() {
        val state = new(SubjectForm("Administración de servidores", symbol = "Sv", color = SubjectColor.CORAL))
        assertEquals(SubjectColor.CORAL to "Sv", state.subject.color to state.subject.symbol)
        assertNull(state.keyword)
    }

    @Test
    fun `si el color está ocupado propone otro sin decir que fue por la palabra`() {
        val state = new(SubjectForm("Redes"), listOf(redes.copy(name = "Otra", color = SubjectColor.TURQUOISE)))
        assertEquals(SubjectColor.BLUE, state.subject.color)
        assertNull(state.keyword)
    }

    @Test
    fun `cada dato inválido trae su error`() {
        assertTrue(InputError.NAME_EMPTY in new(SubjectForm("  ")).errors)
        val long = "a".repeat(81)
        assertEquals(setOf(InputError.NAME_TOO_LONG, InputError.TEACHER_TOO_LONG), new(SubjectForm(long, long)).errors)
        assertEquals(setOf(InputError.SYMBOL_INVALID), new(SubjectForm("Redes", symbol = "")).errors)
    }

    @Test
    fun `tres días con horas distintas quedan en una sola materia, en orden`() {
        val form = SubjectForm("Redes", days = setOf(FRIDAY, MONDAY, TUESDAY))
            .with(FRIDAY, listOf(hours(12, 14)))
            .with(MONDAY, listOf(hours(7, 9)))
            .with(TUESDAY, listOf(hours(16, 17), hours(10, 11)))
        val state = new(form)
        assertTrue(state.isValid)
        assertEquals(
            listOf(
                ClassTime(MONDAY, seven, nine),
                ClassTime(TUESDAY, LocalTime.of(10, 0), LocalTime.of(11, 0)),
                ClassTime(TUESDAY, LocalTime.of(16, 0), LocalTime.of(17, 0)),
                ClassTime(FRIDAY, LocalTime.of(12, 0), LocalTime.of(14, 0)),
            ),
            state.subject.classTimes,
        )
    }

    @Test
    fun `un día recién elegido empieza vacío y no copia la hora de otro`() {
        val state = edit { toggle(FRIDAY) }
        assertEquals(listOf(ClassHours()), state.form.on(FRIDAY))
        assertEquals(FRIDAY to 0, state.firstHourError)
        assertFalse(state.isValid)
        assertEquals(redes.classTimes, state.subject.classTimes)
    }

    @Test
    fun `quitar un día quita sus horas y volver a elegirlo las recupera`() {
        val without = edit { toggle(WEDNESDAY) }
        assertEquals(redes.classTimes.take(1), without.subject.classTimes)
        assertTrue(without.isValid && without.changed)
        val again = edit { toggle(WEDNESDAY).toggle(WEDNESDAY) }
        assertEquals(redes, again.subject)
        assertFalse(again.changed)
        assertFalse(edit { toggle(FRIDAY).with(FRIDAY, listOf(hours(7, 9))).toggle(FRIDAY) }.changed)
    }

    @Test
    fun `cada clase trae su error, y el primero es el del primer día`() {
        assertEquals(listOf(InputError.CLASS_TIME_MISSING), mondayErrors(ClassHours(seven)))
        assertEquals(listOf(InputError.CLASS_TIME_ORDER), mondayErrors(hours(9, 7)))
        assertEquals(listOf(null), mondayErrors(hours(8, 13)))
        assertEquals(listOf(InputError.CLASS_TOO_LONG), mondayErrors(hours(8, 20)))
        assertEquals(listOf(null, null), mondayErrors(hours(10, 11), hours(16, 17)))
        assertEquals(listOf(null, null), mondayErrors(hours(10, 11), hours(11, 12)))
        assertEquals(listOf(null, null), mondayErrors(hours(10, 11), hours(9, 10)))
        assertEquals(listOf(null, InputError.CLASS_OVERLAP), mondayErrors(hours(10, 12), hours(11, 13)))
        assertEquals(listOf(null, InputError.CLASS_TIME_MISSING), mondayErrors(hours(10, 12), ClassHours()))
        val state = edit { with(WEDNESDAY, listOf(hours(7, 9), hours(8, 10))).toggle(FRIDAY) }
        assertEquals(WEDNESDAY to 1, state.firstHourError)
    }

    @Test
    fun `abrir una materia la muestra igual, con la hora de cada día, y sin cambios`() {
        val state = edit { this }
        assertEquals(redes, state.subject)
        assertEquals(listOf(hours(7, 9)) to listOf(hours(9, 11)), state.form.on(MONDAY) to state.form.on(WEDNESDAY))
        assertFalse(state.changed)
        assertFalse(state.isNew)
    }

    @Test
    fun `cambiar el nombre o un día no toca lo demás`() {
        assertEquals(redes.copy(name = "Bases de datos"), edit { copy(name = "Bases de datos") }.subject)
        val moved = edit { with(MONDAY, listOf(hours(8, 9))) }.subject.classTimes
        assertEquals(listOf(ClassTime(MONDAY, LocalTime.of(8, 0), nine), redes.classTimes[1]), moved)
    }

    @Test
    fun `un nombre repetido se avisa, pero el propio no choca`() {
        assertEquals(setOf(InputError.NAME_TAKEN), new(SubjectForm(" rédes "), listOf(redes)).errors)
        val saved = listOf(redes, redes.copy(id = 6, name = "Ética"))
        assertTrue(edit(saved) { copy(name = "REDES") }.isValid)
        assertEquals(setOf(InputError.NAME_TAKEN), edit(saved) { copy(name = "etica") }.errors)
    }

    private val bases = redes.copy(id = 6, name = "Bases de datos", classTimes = listOf(ClassTime(MONDAY, LocalTime.of(8, 0), LocalTime.of(10, 0))))

    @Test
    fun `cruzarse con otra materia se avisa en la clase que se cruza`() {
        val form = SubjectForm("Ética", days = setOf(MONDAY, FRIDAY))
        val state = new(form.with(MONDAY, listOf(hours(6, 7), hours(9, 11))).with(FRIDAY, listOf(hours(8, 10))), listOf(bases))
        assertEquals(setOf(InputError.SUBJECT_OVERLAP), state.errors)
        assertEquals(mapOf(bases to bases.classTimes), state.clashes)
        assertEquals(MONDAY to 1, state.firstHourError)
        assertEquals(listOf("Bases de datos"), state.clashesOf(MONDAY, 1))
        assertEquals(emptyList<String>(), state.clashesOf(MONDAY, 0))
        assertTrue(state.onlyClashes)
        assertFalse(state.isValid)
        // Primero lo que falta en los campos.
        assertFalse(new(state.form.copy(symbol = ""), listOf(bases)).onlyClashes)
        assertFalse(new(state.form.with(FRIDAY, listOf(ClassHours())), listOf(bases)).onlyClashes)
    }

    @Test
    fun `quien ya tenía un cruce edita lo demás, pero no sus horas`() {
        val saved = listOf(redes, bases)
        assertTrue(edit(saved) { copy(name = "Redes II", teacher = "") }.isValid)
        assertEquals(setOf(InputError.SUBJECT_OVERLAP), edit(saved) { toggle(WEDNESDAY) }.errors)
        assertTrue(edit(saved) { with(MONDAY, listOf(hours(10, 12))) }.isValid)
    }

    @Test
    fun `Empieza abre donde termina la última clase del día`() {
        val form = SubjectForm("Ética", days = setOf(MONDAY, TUESDAY)).with(MONDAY, listOf(ClassHours()))
        assertEquals(LocalTime.of(10, 0), new(form, listOf(redes, bases)).startOn(MONDAY))
        // También cuentan las de este formulario.
        val own = form.with(MONDAY, listOf(hours(13, 15), ClassHours()))
        assertEquals(LocalTime.of(15, 0), new(own, listOf(redes, bases)).startOn(MONDAY))
    }

    @Test
    fun `sin clases ese día, Empieza abre en la hora de entrada más común`() {
        val week = redes.copy(
            classTimes = listOf(
                ClassTime(MONDAY, nine, LocalTime.of(10, 0)),
                ClassTime(TUESDAY, seven, nine),
                ClassTime(TUESDAY, nine, LocalTime.of(11, 0)),
                ClassTime(WEDNESDAY, nine, LocalTime.of(11, 0)),
            ),
        )
        assertEquals(nine, new(null, listOf(week)).startOn(FRIDAY))
        // Empatadas, la más temprana.
        assertEquals(seven, new(null, listOf(redes)).startOn(FRIDAY))
        assertEquals(seven, new(null).startOn(FRIDAY))
    }

    @Test
    fun `Termina abre una hora después sin pasar al otro día`() {
        assertEquals(LocalTime.of(8, 0), seven.oneHourLater())
        assertEquals(LocalTime.of(23, 59), LocalTime.of(23, 30).oneHourLater())
    }

    @Test
    fun `volver a dejar todo como estaba ya no cuenta como cambio`() {
        assertTrue(new(SubjectForm("R")).changed)
        assertFalse(new(SubjectForm()).changed)
        assertFalse(edit { copy(name = "Otra").copy(name = "Redes") }.changed)
    }

    @Test
    fun `lo escrito se puede guardar y leer si Android cierra el proceso`() {
        val forms = listOf(SubjectForm(), edit { toggle(MONDAY).toggle(FRIDAY).with(FRIDAY, listOf(ClassHours(seven), ClassHours())) }.form)
        val bytes = ByteArrayOutputStream().also { out -> ObjectOutputStream(out).use { it.writeObject(ArrayList(forms)) } }.toByteArray()
        assertEquals(forms, ObjectInputStream(ByteArrayInputStream(bytes)).use { it.readObject() })
    }
}
