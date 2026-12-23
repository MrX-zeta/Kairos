package com.luis.kairos.core.classroom

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

/** Android usa otras expresiones regulares que las pruebas unitarias. */
class ClassroomTextTest {
    @Test
    fun detectaYLimpiaIgualQueEnLasPruebasUnitarias() {
        val published = LocalDate.parse("2026-11-05")
        val dates = listOf(
            "mañana por la mañana habrá una reunión [...] el lunes de la próxima semana tendremos examen",
            "📝 A las 9 a.m. es el EXAMEN del día jueves:\n25/11/2026",
            "Ya subí las notas del examen\nMañana no hay clase",
        ).map { detectExam(it, published)?.date?.toString() }
        assertEquals(listOf("2026-11-09", "2026-11-25", null), dates)
        assertEquals("Bases de datos en la nube", cleanCourseName("2026.C3.7A.BASES DE DATOS EN LA NUBE"))
    }
}
