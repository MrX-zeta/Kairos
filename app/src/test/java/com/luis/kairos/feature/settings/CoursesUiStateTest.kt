package com.luis.kairos.feature.settings

import com.luis.kairos.core.classroom.Course
import com.luis.kairos.core.data.InputError
import com.luis.kairos.core.data.Subject
import com.luis.kairos.core.data.SubjectColor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CoursesUiStateTest {
    private val networks = Subject(5, "Redes", "Re", SubjectColor.TURQUOISE)
    private val calculus = Subject(6, "Cálculo", "Ca", SubjectColor.BLUE)
    private val saved = listOf(calculus, networks)
    private val courses = listOf(Course("b", "7A-REDES"), Course("a", "7A-BASES DE DATOS"))

    @Test
    fun `los cursos nuevos llegan sin marcar y proponen la materia que se llama igual`() {
        val state = state()
        assertEquals(listOf(false, false), state.items.map { it.marked })
        assertEquals(networks, state.items[0].subject)
        assertEquals("Bases de datos", state.items[1].subject.name)
        assertEquals(0L, state.items[1].subject.id)
        assertFalse(state.changed)
    }

    @Test
    fun `uno ya enlazado llega marcado y quitarlo es un cambio`() {
        val links = mapOf("b" to 6L)
        val state = state(links)
        assertTrue(state.items[0].marked)
        assertEquals(calculus, state.items[0].subject)
        assertFalse(state.changed)

        val removed = state(links, "b" to CourseChoice(false, "Redes", 6))
        assertTrue(removed.changed)
        // Al arrepentirse vuelve a la que tenía, no a la que se llama igual.
        assertEquals(calculus, removed.items[0].subject)
    }

    @Test
    fun `una materia no se ofrece a dos cursos`() {
        val state = state(choices = arrayOf("b" to CourseChoice(true, "Redes", 5)))
        assertEquals(listOf(calculus, networks), state.items[0].options)
        assertEquals(listOf(calculus), state.items[1].options)
        assertTrue(state.isValid)
    }

    @Test
    fun `el nombre de una nueva no se repite ni queda vacio`() {
        fun errors(first: String, second: String) = state(
            choices = arrayOf("b" to CourseChoice(true, first, 0), "a" to CourseChoice(true, second, 0)),
        ).items.map { it.errors }
        assertEquals(listOf(setOf(InputError.NAME_TAKEN), emptySet()), errors("redes", "Física"))
        assertEquals(listOf(emptySet(), setOf(InputError.NAME_TAKEN)), errors("Física", "fisica"))
        assertEquals(listOf(setOf(InputError.SYMBOL_INVALID), emptySet()), errors("101", "Física"))
        assertTrue(InputError.NAME_EMPTY in errors(" ", "Física").first())
    }

    @Test
    fun `dos nuevas no reciben el mismo color`() {
        val items = state(
            choices = arrayOf("b" to CourseChoice(true, "Uno", 0), "a" to CourseChoice(true, "Dos", 0)),
        ).items
        assertEquals(4, (items.map { it.subject.color } + saved.map { it.color }).toSet().size)
    }

    private fun state(links: Map<String, Long> = emptyMap(), vararg choices: Pair<String, CourseChoice>) =
        coursesUiState(courses, saved, links, mapOf(*choices))
}
