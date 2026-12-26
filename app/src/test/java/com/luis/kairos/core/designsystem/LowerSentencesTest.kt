package com.luis.kairos.core.designsystem

import org.junit.Assert.assertEquals
import org.junit.Test

class LowerSentencesTest {
    private fun check(expected: String, text: String, vararg names: String) = assertEquals(expected, text.lowerSentences(names.toList()))

    @Test
    fun `una oración solo baja su primera letra`() {
        check("examen de Redes", "Examen de Redes")
        check("¿eliminar el examen de Redes?", "¿Eliminar el examen de Redes?")
        check("únete", "Únete")
        check("ya en minúsculas", "ya en minúsculas")
        check("", "")
    }

    @Test
    fun `cada oración baja la suya`() {
        check("también se borran sus avisos. no se puede deshacer.", "También se borran sus avisos. No se puede deshacer.")
        check("de 9:00 a 11:00. cambia la hora", "De 9:00 a 11:00. Cambia la hora")
        check("hoy\nmañana", "Hoy\nMañana")
        check("¿seguro? ¡claro!", "¿Seguro? ¡Claro!")
    }

    @Test
    fun `los nombres que conocemos no bajan aunque abran la oración`() {
        check("Gemini los está leyendo. espera", "Gemini los está leyendo. Espera")
        check("listo. Google ya respondió", "Listo. Google ya respondió")
        check("Kairos会提醒你", "Kairos会提醒你")
        check("I’m ready", "I’m ready")
        check("in Kairos", "In Kairos")
    }

    @Test
    fun `una sigla se queda como está`() {
        check("PDF", "PDF")
        check("PDF de 3 páginas. JPG no", "PDF de 3 páginas. JPG no")
    }

    @Test
    fun `en alemán los sustantivos y las fechas conservan la suya`() {
        check("die Prüfung wurde gelöscht. alle Erinnerungen auch", "Die Prüfung wurde gelöscht. Alle Erinnerungen auch")
        check("am 29. Dezember", "Am 29. Dezember")
    }

    @Test
    fun `lo que alguien escribió va como lo escribió`() {
        check("Redes, sesión 2", "Redes, sesión 2", "Redes")
        check("Redes: lunes\nRedes II: martes", "Redes: lunes\nRedes II: martes", "Redes", "Redes II")
        check("redes gespeichert", "redes gespeichert", "redes")
        check("examen de E", "Examen de E", "E")
        check("examen de C++ (I)", "Examen de C++ (I)", "C++ (I)")
        check("«Examen. Traer lápiz. Gracias»", "«Examen. Traer lápiz. Gracias»")
        check("sin resultados para «Redes». prueba otra", "Sin resultados para «Redes». Prueba otra")
        check("examen de hoy", "Examen de hoy", "Redes", "")
    }
}
