package com.luis.kairos.core.designsystem

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TerminalSheetTest {
    private val marks = listOf(SheetMark(0, "redes"))

    private class Page(val text: String, val inks: List<Int>)

    private fun Sheet.page(): Page {
        val chars = CharArray(COLUMNS)
        val inks = IntArray(COLUMNS)
        val text = StringBuilder()
        val all = (0 until ROWS).flatMap { fill(it, chars, inks); text.append(chars); inks.toList() }
        return Page("$text", all)
    }

    @Test
    fun `en 25 minutos se escribe un lugar por segundo, y con otra duración se reparten`() {
        assertEquals(0, placesWritten(1_500_000, 1_500_000))
        assertEquals(396, placesWritten(1_104_000, 1_500_000))
        assertEquals(PLACES, placesWritten(0, 1_500_000))
        listOf(5, 10, 15, 50).forEach { assertEquals(PLACES / 2, placesWritten(it * 30_000L, it * 60_000L)) }
    }

    @Test
    fun `lo escrito repite la materia y el cursor va en el lugar que sigue`() {
        val page = Sheet(SheetDigits(1_104), 396, marks).page()
        assertTrue(page.text.startsWith("redes · redes · redes · "))
        assertEquals(396, page.text.indexOf('_'))
        // Después del cursor solo hay puntos, cifras y su espacio.
        assertEquals(setOf('·', '#', ' '), page.text.substring(397).toSet())
    }

    @Test
    fun `las cifras llevan un lugar libre alrededor`() {
        // 18:24, renglón por renglón.
        val rows = Sheet(SheetDigits(1_104), 0, marks).page().text.chunked(COLUMNS)
        assertEquals("      ####     ######        ######         ####  ", rows[8].replace('·', ' '))
        assertEquals("      ####   ####  #### ##       ####   ########  ", rows[12].replace('·', ' '))
        assertEquals("    ########   ######      ##########       ####  ", rows[21].replace('·', ' '))
        rows.forEach { assertTrue(it, "·#" !in it && "#·" !in it) }
    }

    @Test
    fun `al cambiar de materia lo escrito se conserva`() {
        val changed = marks.writing("bases de datos", 13)
        val text = (0 until 40).map { changed.letterAt(it) }.joinToString("")
        assertEquals("redes · redes · bases de datos · bases d", text)
        assertEquals(changed, changed.writing("bases de datos", 300))
        // Al empezar otra fase no queda nada de la anterior.
        assertEquals(listOf(SheetMark(0, "bases de datos")), changed.writing("bases de datos", 0))
        // Sin haber escrito nada, solo cambia el nombre.
        assertEquals(listOf(SheetMark(0, "ética")), marks.writing("ética", 0))
    }

    @Test
    fun `un nombre que rompería la cuadrícula se cambia por kairos`() {
        // Como la fuente: lo que no trae mide otra cosa.
        val width = { text: String -> text.sumOf { if (it.code < 0x500) 6.0 else 10.0 }.toFloat() }
        assertEquals("ética i", sheetName(" Ética I ", "kairos", width))
        assertEquals("ética", sheetName("E\u0301tica", "kairos", width))
        listOf("", "数据库", "Redes 🌐").forEach { assertEquals("kairos", sheetName(it, "kairos", width)) }
    }

    @Test
    fun `la franja va de la hoja escrita a la hoja limpia`() {
        fun at(wave: Float) = Sheet(SheetDigits(300), 0, emptyList(), wave = wave, oldDone = 900, oldMarks = marks).page()
        val before = at(0f)
        assertTrue(before.text.startsWith("redes · redes"))
        assertEquals(0, before.inks.count { it >= SCRAMBLED })
        val middle = at(0.4f)
        assertTrue(middle.inks.count { it >= SCRAMBLED } in 100..900)
        assertEquals(CURSOR, middle.inks[0])
        assertEquals(OLD_LETTER, middle.inks[17 * COLUMNS + 49])
        val after = at(1f)
        assertEquals(setOf(CURSOR, DOT, DIGIT, BLANK), after.inks.toSet())
        // Cada letra cambia ocho veces por segundo, como máximo: en menos de un octavo es la misma.
        assertEquals(at(0.600f).text.substring(600, 650), at(0.605f).text.substring(600, 650))
        assertNotEquals(at(0.5f).text, at(0.6f).text)
    }

    @Test
    fun `al empezar, las cifras se arman desde los puntos`() {
        fun lit(entry: Float) = Sheet(SheetDigits(1_500), 0, marks, entry).page().text.count { it == '#' }
        val steps = listOf(0f, 0.2f, 0.4f, 0.7f, 1f).map(::lit)
        assertEquals(0, steps.first())
        assertEquals(steps.sorted(), steps)
        assertEquals(steps[3], steps[4])
    }
}
