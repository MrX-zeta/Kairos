package com.luis.kairos.core.designsystem

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KairosTitleTest {
    @Test
    fun `cada letra tarda 45 ms, y todas 420 como mucho`() {
        assertEquals(0, typedLetters(8, 44f))
        assertEquals(1, typedLetters(8, 45f))
        assertEquals(8, typedLetters(8, 360f))
        assertEquals(19, typedLetters(20, 419f))
        assertEquals(20, typedLetters(20, 420f))
        assertEquals(20, typedLetters(20, TITLE_READY))
    }

    @Test
    fun `el cursor parpadea dos veces y se va`() {
        val seen = (0..2_000 step 10).map { cursorOn(8, it.toFloat()) }
        // Encendido mientras se escribe y en el primer parpadeo; luego se apaga, vuelve y se va.
        assertEquals(listOf(true, false, true, false), seen.fold(emptyList<Boolean>()) { all, on -> if (all.lastOrNull() == on) all else all + on })
        assertTrue(cursorOn(8, 200f))
        assertFalse(cursorOn(8, titleMs(8)))
        assertFalse(cursorOn(0, TITLE_READY))
    }
}
