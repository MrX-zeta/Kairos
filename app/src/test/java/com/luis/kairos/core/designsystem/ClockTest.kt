package com.luis.kairos.core.designsystem

import org.junit.Assert.assertEquals
import org.junit.Test

class ClockTest {
    private val focus = 25 * 60_000L

    @Test
    fun `las marcas apagadas siguen al tiempo transcurrido`() {
        // El ejemplo de Figma: con 18:24 de 25 minutos hay 26 marcas apagadas.
        val cases = mapOf(focus to 0, 1_104_000L to 26, focus / 2 to 50, 1L to 99, 0L to 100)
        assertEquals(cases, cases.mapValues { (remaining, _) -> elapsedMarks(remaining, focus).toInt() })
    }

    @Test
    fun `cada marca se apaga justo cuando toca, sin errores de redondeo`() {
        val expected = (0..100).toList()
        assertEquals(expected, expected.map { elapsedMarks(focus - focus / 100 * it, focus).toInt() })
    }

    @Test
    fun `un tiempo fuera de rango no apaga de más ni de menos`() {
        assertEquals(0f, elapsedMarks(focus + 1_000, focus))
        assertEquals(100f, elapsedMarks(-1_000, focus))
        assertEquals(0f, elapsedMarks(0, 0))
    }

    @Test
    fun `una celda se llena al cumplirse su minuto`() {
        val cases = mapOf(focus to 0, focus - 59_999 to 0, focus - 60_000 to 1, 1_104_000L to 6, 0L to 25)
        assertEquals(cases, cases.mapValues { (remaining, _) -> elapsedMinutes(remaining, focus) })
    }

    @Test
    fun `hay una celda por minuto y un minuto empezado cuenta completo`() {
        assertEquals(listOf(0, 1, 1, 2, 25), listOf(0L, 1L, 60_000L, 60_001L, focus).map(::totalMinutes))
    }

    @Test
    fun `el reloj arranca en el total y llega a cero al terminar`() {
        val cases = mapOf(focus to "25:00", focus - 1 to "25:00", 1_104_000L to "18:24", 9_000L to "0:09", 1L to "0:01", 0L to "0:00")
        assertEquals(cases, cases.mapValues { (remaining, _) -> formatClock(remaining) })
    }
}
