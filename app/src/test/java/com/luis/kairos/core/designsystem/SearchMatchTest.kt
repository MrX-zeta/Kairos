package com.luis.kairos.core.designsystem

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

    private fun String.at(query: String) = matchRange(this, query)?.let(::substring)
}
