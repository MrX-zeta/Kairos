package com.luis.kairos.core.designsystem

import kotlin.math.sqrt
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class KairosOrbTest {
    private val cube = Cube()

    private fun at(time: Long) = cube.apply { turn(time) }.turned.copyOf()

    private fun cell(time: Long, index: Int) = at(time).copyOfRange(index * 3, index * 3 + 3)

    @Test
    fun `el cubo gira como en la demo aprobada`() {
        REFERENCE.forEach { (time, cells) ->
            cells.forEach { (index, place) -> assertArrayEquals("$time $index", place, cell(time, index), 0.001f) }
        }
    }

    @Test
    fun `el cubo se revuelve, se resuelve y descansa`() {
        val solved = at(0)
        assertFalse(solved.contentEquals(at(Cube.SOLVED_AT / 2)))
        listOf(Cube.SOLVED_AT, Cube.CYCLE - 1, Cube.CYCLE).forEach { assertArrayEquals("$it", solved, at(it), 0.001f) }
        assertEquals(0f, cube.turn(Cube.SOLVED_AT + 1))
        // Ninguna celda se sale de la esfera.
        (0 until Cube.CYCLE step 97).forEach { time ->
            at(time).asList().chunked(3) { (x, y, z) -> assertEquals(1f, sqrt(x * x + y * y + z * z), 0.001f) }
        }
    }

    @Test
    fun `la luz del globo se enciende al paso y se apaga despacio, sin destellos`() {
        listOf(0f to 0L, 0.1f to 0L, 1f to 900L, 3f to 1_800L, -2f to 5_000L).zip(listOf(1f, 0.6667f, 0.2847f, 0f, 0.9529f)) { (longitude, time), light ->
            assertEquals(light, sweep(longitude, time), 0.001f)
        }
        // De un cuadro al siguiente, a 60 por segundo, nunca salta.
        val lights = (0L..7_200L step 21).map { sweep(1f, it) }
        assertEquals(0f, lights.min())
        lights.zipWithNext { a, b -> assertEquals(a, b, 0.1f) }
    }

    @Test
    fun `en Terminal la luz se escribe con tres letras`() {
        assertEquals(listOf("·", "·", "+", "+", "#", "#"), listOf(0f, 0.3f, 0.31f, 0.66f, 0.67f, 1f).map(Letters::letter))
    }

    private companion object {
        /** Dos celdas en tres momentos, sacadas de las fórmulas de la demo. */
        val REFERENCE = mapOf(
            1_200L to mapOf(0 to floatArrayOf(-0.7746f, 0.1823f, -0.6056f), 33 to floatArrayOf(-0.4472f, 0.7605f, 0.4707f)),
            4_600L to mapOf(13 to floatArrayOf(0.4733f, 0.8809f, 0f), 50 to floatArrayOf(0.0306f, -0.9995f, 0f)),
            7_777L to mapOf(33 to floatArrayOf(0.4214f, 0.4716f, 0.7746f), 50 to floatArrayOf(0.0281f, -0.4992f, 0.866f)),
        )
    }
}
