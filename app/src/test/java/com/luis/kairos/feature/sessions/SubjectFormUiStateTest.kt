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
    private val eleven = LocalTime.of(11, 0)

    private val redes = Subject(
        id = 5,
        name = "Redes",
        symbol = "Rd",
        color = SubjectColor.PINK,
        teacher = "Mtro. Iván Cruz",
        classTimes = listOf(ClassTime(MONDAY, seven, nine), ClassTime(WEDNESDAY, seven, nine)),
    )
    private val mixed = redes.copy(classTimes = listOf(ClassTime(MONDAY, seven, nine), ClassTime(WEDNESDAY, nine, eleven)))

    private fun new(form: SubjectForm?, taken: Set<SubjectColor> = emptySet()) = subjectFormUiState(form, original = null, taken)

    /** Lo que queda después de cambiar [original] como lo haría la pantalla. */
    private fun edit(original: Subject, change: SubjectForm.() -> SubjectForm) =
        subjectFormUiState(subjectFormUiState(null, original, emptySet()).form.change(), original, emptySet())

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
        val state = new(SubjectForm("Redes"), taken = setOf(SubjectColor.TURQUOISE))
        assertEquals(SubjectColor.BLUE, state.subject.color)
        assertNull(state.keyword)
    }

    @Test
    fun `cada dato inválido trae su error`() {
        assertTrue(InputError.NAME_EMPTY in new(SubjectForm("  ")).errors)
        val long = "a".repeat(81)
        assertEquals(setOf(InputError.NAME_TOO_LONG, InputError.TEACHER_TOO_LONG), new(SubjectForm(long, long)).errors)
        assertEquals(setOf(InputError.SYMBOL_INVALID), new(SubjectForm("Redes", symbol = "")).errors)
        assertEquals(
            setOf(InputError.CLASS_TIME_ORDER),
            new(SubjectForm("Redes", days = setOf(MONDAY), start = nine, end = seven)).errors,
        )
    }

    @Test
    fun `un día sin hora no se puede guardar, y sin días la hora no estorba`() {
        val noHours = new(SubjectForm("Redes", days = setOf(MONDAY), start = seven))
        assertEquals(false to true, noHours.missingStart to noHours.missingEnd)
        assertFalse(noHours.isValid)
        val noDays = new(SubjectForm("Redes", start = nine, end = seven))
        assertTrue(noDays.isValid)
        assertEquals(emptyList<ClassTime>(), noDays.subject.classTimes)
    }

    @Test
    fun `la misma hora se guarda en cada día, en orden`() {
        val state = new(SubjectForm("Redes", days = setOf(FRIDAY, MONDAY), start = seven, end = nine))
        assertEquals(listOf(ClassTime(MONDAY, seven, nine), ClassTime(FRIDAY, seven, nine)), state.subject.classTimes)
    }

    @Test
    fun `abrir una materia la muestra igual y sin cambios`() {
        val state = subjectFormUiState(null, redes, emptySet())
        assertEquals(redes, state.subject)
        assertEquals(seven to nine, state.form.start to state.form.end)
        assertFalse(state.changed)
        assertFalse(state.isNew)
    }

    @Test
    fun `cambiar el nombre no toca su símbolo, su color ni las horas distintas de cada día`() {
        val state = edit(mixed) { copy(name = "Bases de datos") }
        assertEquals(mixed.copy(name = "Bases de datos"), state.subject)
        assertTrue(state.mixedHours)
        assertTrue(state.changed && state.isValid)
    }

    @Test
    fun `con horas distintas, quitar un día conserva las demás y agregar uno pide la hora`() {
        assertEquals(mixed.classTimes.take(1), edit(mixed) { copy(days = days - WEDNESDAY) }.subject.classTimes)
        val added = edit(mixed) { copy(days = days + FRIDAY) }
        assertTrue(added.missingStart && added.missingEnd)
        assertEquals(mixed.classTimes, added.subject.classTimes)
    }

    @Test
    fun `elegir otra hora la cambia en todos los días`() {
        val state = edit(mixed) { copy(start = nine, end = eleven) }
        assertEquals(listOf(ClassTime(MONDAY, nine, eleven), ClassTime(WEDNESDAY, nine, eleven)), state.subject.classTimes)
        assertFalse(state.mixedHours)
    }

    @Test
    fun `agregar un día a una materia con una sola hora usa esa hora`() {
        val state = edit(redes) { copy(days = days + FRIDAY) }
        assertEquals(redes.classTimes + ClassTime(FRIDAY, seven, nine), state.subject.classTimes)
    }

    @Test
    fun `volver a dejar todo como estaba ya no cuenta como cambio`() {
        assertTrue(new(SubjectForm("R")).changed)
        assertFalse(new(SubjectForm()).changed)
        assertFalse(edit(redes) { copy(name = "Otra").copy(name = "Redes") }.changed)
    }

    @Test
    fun `lo escrito se puede guardar y leer si Android cierra el proceso`() {
        val forms = listOf(SubjectForm(), SubjectForm("Redes", "Iván", "Rd", SubjectColor.PINK, setOf(MONDAY) + FRIDAY - MONDAY, seven, nine))
        val bytes = ByteArrayOutputStream().also { out -> ObjectOutputStream(out).use { it.writeObject(ArrayList(forms)) } }.toByteArray()
        assertEquals(forms, ObjectInputStream(ByteArrayInputStream(bytes)).use { it.readObject() })
    }
}
