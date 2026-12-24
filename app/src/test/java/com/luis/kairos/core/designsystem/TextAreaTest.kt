package com.luis.kairos.core.designsystem

import org.junit.Assert.assertEquals
import org.junit.Test

class TextAreaTest {
    @Test
    fun `lo que no cabe nunca borra lo que ya estaba`() {
        assertEquals("abcde", "abc".fit("abcde", 5))
        assertEquals("abcde", "abc".fit("abcdefg", 5))
        assertEquals("abcde", "".fit("abcdefg", 5))
        assertEquals("abXcd", "abcd".fit("abXXcd", 5))
        assertEquals("abcde", "abcde".fit("abXcde", 5))
        assertEquals("XXXXX", "abcde".fit("XXXXXXX", 5))
        assertEquals("ab", "abcde".fit("ab", 5))
    }
}
