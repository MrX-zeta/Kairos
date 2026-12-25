package com.luis.kairos.core.classroom

import org.junit.Assert.assertEquals
import org.junit.Test

class CourseNameTest {
    @Test
    fun `quita el grupo y el periodo del inicio`() {
        val names = mapOf(
            "7A-Ética y Legislación en TI" to "Ética y Legislación en TI",
            "2026.C3.7A.Bases de datos en la nube" to "Bases de datos en la nube",
            "263 7A Seguridad Informática" to "Seguridad Informática",
            "  7A – REDES DE DATOS " to "Redes de datos",
            "ÉTICA" to "Ética",
            "Inglés 5" to "Inglés 5",
            "C++ y Java" to "C++ y Java",
            // Solo códigos: queda como venía.
            "2026.C3.7A" to "2026.C3.7A",
            "7A - " to "7A -",
            "" to "",
        )
        assertEquals(names.values.toList(), names.keys.map(::cleanCourseName))
    }
}
