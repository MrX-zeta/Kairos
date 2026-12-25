package com.luis.kairos.core.designsystem

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HeatDayTest {
    private fun block(seed: Int) = List(7) { row -> List(12) { heatPixel(it, row, seed) } }

    @Test
    fun `el mismo día sale siempre igual y otro no`() {
        assertEquals(block(40), block(40))
        assertNotEquals(block(40), block(41))
    }

    @Test
    fun `solo la orilla se gasta y faltan las cuatro esquinas`() {
        (1..366).forEach { seed ->
            val block = block(seed)
            assertEquals(4, block.flatten().count { it == HeatPixel.NONE })
            assertTrue(block.subList(1, 6).all { row -> row.subList(3, 9).all { it == HeatPixel.FULL } })
        }
    }
}
