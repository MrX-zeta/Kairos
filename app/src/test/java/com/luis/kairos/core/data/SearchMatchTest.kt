package com.luis.kairos.core.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SearchMatchTest {

    @Test
    fun `la coincidencia ignora acentos y mayúsculas`() {
        assertEquals("ser", "Administración de servidores".at("SER"))
        assertEquals("Cálc", "Examen de Cálculo".at("calc"))
        assertEquals("Etica", "Etica".at("ética "))
    }

    @Test
    fun `sin coincidencia o sin búsqueda no hay negrita`() {
        assertNull(matchRange("Redes", "sql"))
        assertNull(matchRange("Redes", "  "))
    }

    @Test
    fun `prefiere el principio de una palabra, como el orden de la búsqueda`() {
        assertEquals(16..18, matchRange("Conservación de servidores", "ser"))
        assertEquals("ser", "Conservación".at("ser"))
    }

    @Test
    fun `la eñe no es una ene`() {
        assertNull(matchRange("Peña", "pena"))
        assertEquals("Peña", "Luis Peña".at("PEÑA"))
    }

    private fun String.at(query: String) = matchRange(this, query)?.let(::substring)
}
