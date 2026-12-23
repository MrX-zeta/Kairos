package com.luis.kairos.core.data

import org.junit.Assert.assertEquals
import org.junit.Test

class SubjectSuggestionTest {

    private fun color(name: String, vararg taken: SubjectColor) = suggestColor(name, taken.toSet())

    @Test
    fun `la palabra específica gana a la general`() {
        assertEquals(ColorSuggestion(SubjectColor.GREEN, "servidores"), color("Administración de servidores"))
        assertEquals("As", suggestSymbol("Administración de servidores"))
    }

    @Test
    fun `inteligencia artificial es IA y violeta`() {
        val name = "Programación para Inteligencia Artificial"
        assertEquals(ColorSuggestion(SubjectColor.VIOLET, "inteligencia artificial"), color(name))
        assertEquals("IA", suggestSymbol(name))
    }

    @Test
    fun `acentos y mayúsculas no cambian el resultado`() {
        listOf("Cálculo", "calculo", "CÁLCULO").forEach {
            assertEquals(ColorSuggestion(SubjectColor.AMBER, "cálculo"), color(it))
            assertEquals("Ca", suggestSymbol(it))
        }
    }

    @Test
    fun `solo cuentan las palabras completas`() {
        assertEquals(null, color("Historia").keyword) // contiene «ia»
    }

    @Test
    fun `un color ocupado pasa al siguiente libre y ya no cita la palabra`() {
        assertEquals(ColorSuggestion(SubjectColor.BLUE, null), color("Redes", SubjectColor.TURQUOISE))
        assertEquals(ColorSuggestion(SubjectColor.GREEN, null), color("Ética", SubjectColor.OLIVE))
    }

    @Test
    fun `con los ocho ocupados se repite el sugerido`() {
        assertEquals(
            ColorSuggestion(SubjectColor.TURQUOISE, "redes"),
            color("Redes", *SubjectColor.entries.toTypedArray()),
        )
    }

    @Test
    fun `sin palabra conocida toma el primer color libre`() {
        assertEquals(ColorSuggestion(SubjectColor.TURQUOISE, null), color("Historia", SubjectColor.GREEN))
    }

    @Test
    fun `el símbolo ignora conectores, números y signos`() {
        assertEquals("Bd", suggestSymbol("Bases de datos"))
        assertEquals("Ca", suggestSymbol("Cálculo 2"))
        assertEquals("C", suggestSymbol("C++"))
        assertEquals("数据", suggestSymbol("数据库"))
        assertEquals("", suggestSymbol("  "))
    }
}
