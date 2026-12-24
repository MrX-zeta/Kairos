package com.luis.kairos.core.classroom

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExamDetectorTest {
    private fun detect(published: String, text: String) = detectExam(text, LocalDate.parse(published))?.date?.toString()

    /** Jueves 5 de noviembre de 2026. */
    private fun detect(text: String) = detect("2026-11-05", text)

    @Test
    fun `los siete anuncios reales`() {
        val cases = listOf(
            Triple("2026-11-05", "mañana por la mañana habrá una reunión [...] el lunes de la próxima semana tendremos examen", "2026-11-09"),
            Triple("2026-09-18", "estudiar para el examen del lunes de la próxima semana", "2026-09-21"),
            Triple("2026-11-23", "El día de hoy no tendremos la sesión [...] examen del día miércoles 25 de noviembre", "2026-11-25"),
            Triple("2026-10-26", "la fecha de evaluación de contenido es el jueves: 29/10/2026", "2026-10-29"),
            Triple("2026-11-04", "Martes 10 de Noviembre evaluacion U3", "2026-11-10"),
            Triple("2026-11-30", "presentación de la clase de hoy [...] estudiar para su próximo examen", null),
            Triple("2026-10-20", "Calificaciones de la unidad 2 [...] subiré las calificaciones mañana", null),
        )
        cases.forEach { (published, text, expected) -> assertEquals(text, expected, detect(published, text)) }
    }

    @Test
    fun `cada forma de decir la fecha`() {
        assertEquals("2026-11-25", detect("Examen 25 de noviembre"))
        assertEquals("2027-01-07", detect("examen próximo, jueves 7 de enero"))
        assertEquals("2026-12-29", detect("EVALUACIONES 29/12/2026"))
        assertEquals("2026-12-01", detect("Exámenes: 1/12"))
        assertEquals("2026-11-06", detect("Mañana hay examen"))
        assertEquals("2026-11-07", detect("Pasado mañana hay examen"))
        assertEquals("2026-11-09", detect("El examen es el lunes"))
        assertEquals("2026-11-09", detect("El examen es el próximo lunes"))
        assertEquals("2026-11-13", detect("El examen es el viernes de la próxima semana"))
        assertEquals("2026-11-16", detect("El examen es el lunes 16"))
        assertEquals("2026-11-09", detect("El examen es el lunes 7 a.m."))
    }

    @Test
    fun `un día sin más es el siguiente, aunque se publique ese mismo día`() {
        assertEquals("2026-11-12", detect("Examen el jueves"))
        assertEquals("2026-11-12", detect("2026-11-02", "Examen el jueves de la próxima semana"))
    }

    @Test
    fun `sin año es la próxima vez que ocurra`() {
        assertEquals("2027-01-10", detect("2026-12-20", "Examen el 10 de enero"))
        assertEquals("2027-01-08", detect("2026-12-31", "Examen el viernes de la próxima semana"))
    }

    @Test
    fun `sin año solo cuenta en los 120 días siguientes`() {
        assertNull(detect("Examen el 29/10"))
        assertNull(detect("Examen el jueves 29/10"))
        assertNull(detect("Examen el 4 de noviembre"))
        assertEquals("2027-03-05", detect("Examen el 5 de marzo"))
        assertNull(detect("Examen el 6 de marzo"))
        assertEquals("2027-03-06", detect("Examen el 6 de marzo de 2027"))
    }

    @Test
    fun `el 29 de febrero solo cuenta si existe y falta poco`() {
        assertNull(detect("Examen el 29/02"))
        assertNull(detect("Examen el 29/02/2027"))
        assertEquals("2028-02-29", detect("2027-11-05", "Examen el 29/02"))
    }

    @Test
    fun `si el día y el número no coinciden manda el número`() {
        assertEquals("2026-11-25", detect("Examen el jueves 25 de noviembre"))
        assertEquals("2026-11-25", detect("Examen el jueves, 25/11"))
        assertEquals("2026-11-25", detect("Examen el 25 de noviembre (jueves)"))
        assertNull(detect("Examen el lunes 31 de noviembre"))
    }

    @Test
    fun `una fecha imposible, pasada, de hoy o a más de un año no cuenta`() {
        listOf("31/11", "10/13", "0/12", "4/11/2026", "5/11", "6/11/2027", "25 de noviembre de 2025").forEach {
            assertNull(it, detect("Examen $it"))
        }
        assertEquals("2027-11-05", detect("Examen 5/11/2027"))
        // Si otra de la oración sí cuenta, gana esa.
        assertEquals("2026-11-20", detect("El examen del 3/11/2026 se cambia al 20/11/2026"))
    }

    @Test
    fun `gana la fecha más cercana a la palabra y en su misma oración`() {
        assertEquals("2026-11-18", detect("Mañana no hay clase, pero el 18 de noviembre es el examen y la entrega queda para el 20 de noviembre"))
        assertNull(detect("Estudien para el examen. Mañana no hay clase"))
        assertNull(detect("Ya subí las notas del examen\nMañana no hay clase"))
        assertEquals("2026-11-18", detect("Fecha del examen:\n18 de noviembre"))
        assertEquals("2026-11-09", detect("A las 9 a.m. es el examen del lunes"))
        assertEquals("2026-11-09", detect("Por la mañana será el examen del lunes"))
    }

    @Test
    fun `solo palabras completas`() {
        assertNull(detect("Vamos a examinar el lunes"))
        assertNull(detect("La autoevaluación es el lunes"))
        assertNull(detect("La tarea es para el lunes"))
        assertNull(detect("Examen de la unidad 25 de noviembrex"))
    }

    @Test
    fun `texto vacío, muy largo y con emojis`() {
        assertNull(detect(""))
        assertNull(detect("examen ".repeat(200_000)))
        assertEquals("2026-11-09", detect("📚🔥 ¡Examen! 📝 examen 😱 el lunes 🙏"))

        val long = detectExam("😀".repeat(300) + " examen el lunes " + "😀".repeat(300), LocalDate.parse("2026-11-05"))
        val excerpt = checkNotNull(long).excerpt
        assertTrue(excerpt, excerpt.startsWith("examen el lunes 😀") && excerpt.endsWith("😀…"))
        assertTrue(excerpt.length <= MAX_EXCERPT_LENGTH)
    }

    @Test
    fun `el texto que se guarda es la oración del examen como venía`() {
        val text = "Buenas tardes, jóvenes.\nEl   Examen de Redes será el LUNES. Traigan lápiz."
        assertEquals("El Examen de Redes será el LUNES.", detectExam(text, LocalDate.parse("2026-11-05"))?.excerpt)
    }
}
