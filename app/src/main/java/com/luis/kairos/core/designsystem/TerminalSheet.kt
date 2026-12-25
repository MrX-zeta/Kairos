package com.luis.kairos.core.designsystem

import java.text.Normalizer
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.sin

internal const val COLUMNS = 50
internal const val ROWS = 30

/** Uno por segundo de 25 minutos. */
internal const val PLACES = COLUMNS * ROWS

/** Donde empieza la primera cifra, y dónde cada una. */
private const val DIGITS_ROW = 8
private val DigitColumns = intArrayOf(2, 13, 27, 38)
private val ColonRows = setOf(4, 5, 8, 9)

/** De 5 × 7 puntos; cada punto ocupa 2 columnas × 2 renglones. */
private val Digits = listOf(
    "01110 11011 11011 11011 11011 11011 01110",
    "00110 01110 00110 00110 00110 00110 01111",
    "01110 11011 00011 00110 01100 11000 11111",
    "11110 00011 00011 01110 00011 00011 11110",
    "00011 00111 01111 11011 11111 00011 00011",
    "11111 11000 11110 00011 00011 11011 01110",
    "01110 11000 11110 11011 11011 11011 01110",
    "11111 00011 00110 00110 01100 01100 01100",
    "01110 11011 11011 01110 11011 11011 01110",
    "01110 11011 11011 11011 01111 00011 01110",
).map { it.split(" ") }

private const val MESS = "#%*+=x:/"

/** Cada letra de la franja cambia ocho veces por segundo, como máximo. */
private const val TICK_MS = 125

/** El ancho de la franja que revuelve las letras, y cuánto recorre para salir de la hoja. */
private const val BAND = 0.28f
private const val SWEEP = 1.5f

/** Los tonos de la franja: la letra se aviva al centro. */
internal const val MESS_TONES = 8

/** Qué va en un lugar. Desde [SCRAMBLED] siguen sus [MESS_TONES] tonos. */
internal const val BLANK = 0
internal const val DOT = 1
internal const val LETTER = 2
internal const val OLD_LETTER = 3
internal const val CURSOR = 4
internal const val DIGIT = 5
internal const val OLD_DIGIT = 6
internal const val SCRAMBLED = 7

/** Entre 0 y 1, siempre igual para los mismos números. */
internal fun noise(a: Int, b: Int): Float = (sin(a * 127.1 + b * 311.7) * 43758.5453).let { (it - floor(it)).toFloat() }

private val EntryOrder = FloatArray(PLACES) { noise(it, 3) }

/** Los lugares que lleva escritos la fase. */
internal fun placesWritten(remainingMs: Long, totalMs: Long): Int =
    if (totalMs <= 0) 0 else ((totalMs - remainingMs.coerceIn(0, totalMs)) * PLACES / totalMs).toInt()

/** Las cifras de la hoja y el lugar libre a su alrededor. [seconds] es lo que falta. */
internal class SheetDigits(val seconds: Long) {
    private val time = "${seconds / 60}".padStart(2, '0') + "${seconds % 60}".padStart(2, '0')
    private val on = BooleanArray(PLACES) { lit(it % COLUMNS, it / COLUMNS - DIGITS_ROW) }
    private val near = BooleanArray(PLACES) { place ->
        (-1..1).any { y -> (-1..1).any { x -> at(place % COLUMNS + x, place / COLUMNS + y) } }
    }

    fun isOn(place: Int) = on[place]
    fun isNear(place: Int) = near[place]

    private fun at(column: Int, row: Int) = column in 0 until COLUMNS && row in 0 until ROWS && on[row * COLUMNS + column]

    private fun lit(column: Int, row: Int): Boolean {
        if (row !in 0..13) return false
        if (column == 24 || column == 25) return row in ColonRows
        val digit = DigitColumns.indexOfLast { column >= it }
        val x = column - (DigitColumns.getOrNull(digit) ?: return false)
        return x < 10 && Digits[time[digit] - '0'][row / 2][x / 2] == '1'
    }
}

/** Desde qué lugar se escribe [name]. */
internal data class SheetMark(val place: Int, val name: String) {
    /** Un nombre nuevo empieza por el separador: no se pega al de antes. */
    private val text = if (place == 0) "$name · " else " · $name"

    fun letterAt(place: Int) = text[(place - this.place) % text.length]
}

/** Lo escrito antes de [done] se conserva; desde ahí sigue [name]. */
internal fun List<SheetMark>.writing(name: String, done: Int): List<SheetMark> {
    val kept = takeWhile { it.place < done }
    return if (kept.lastOrNull()?.name == name) kept else kept + SheetMark(if (kept.isEmpty()) 0 else done, name)
}

/** «bases de datos · bases de datos · » */
internal fun List<SheetMark>.letterAt(place: Int): Char = lastOrNull { it.place <= place }?.letterAt(place) ?: ' '

/** En minúsculas, o [other] si sus letras no miden lo mismo que las de la hoja: romperían la cuadrícula. */
internal fun sheetName(name: String, other: String, width: (String) -> Float): String {
    val text = Normalizer.normalize(name.trim().lowercase(), Normalizer.Form.NFC)
    val cell = width("0")
    val fits = text.isNotEmpty() && text.none(Char::isSurrogate) && abs(width(text) - cell * text.length) < cell / 10
    return if (fits) text else other
}

/** Un momento de la hoja. [wave] va de 0 a 1 mientras cambia la fase; [oldDone] y [oldMarks] son de la que terminó. */
internal class Sheet(
    val digits: SheetDigits,
    val done: Int,
    val marks: List<SheetMark>,
    val entry: Float = 1f,
    val wave: Float = 1f,
    val oldDone: Int = 0,
    val oldMarks: List<SheetMark> = emptyList(),
) {
    private val tick = (wave * KairosMotion.CLOCK_CHANGE / TICK_MS).toInt()

    /** Llena [chars] y [inks] con el renglón [row]. */
    fun fill(row: Int, chars: CharArray, inks: IntArray) = repeat(COLUMNS) { column ->
        val place = row * COLUMNS + column
        val across = if (wave < 1) (wave * SWEEP - (column / COLUMNS.toFloat() + row / ROWS.toFloat()) / 2) / BAND else 1f
        val old = across <= 0
        val ink = when {
            digits.isOn(place) && entry * 1.6f > EntryOrder[place] -> if (old) OLD_DIGIT else DIGIT
            place == done && !old -> CURSOR
            entry >= 1 && digits.isNear(place) -> BLANK
            old && place < oldDone -> OLD_LETTER
            !old && place < done -> LETTER
            else -> DOT
        }
        val mess = across > 0 && across < 1 && ink != DIGIT && ink != BLANK
        inks[column] = if (mess) SCRAMBLED + (sin(across * Math.PI) * (MESS_TONES - 1)).toInt() else ink
        chars[column] = when {
            mess -> MESS[(noise(place, tick) * MESS.length).toInt()]
            ink == DIGIT || ink == OLD_DIGIT -> '#'
            ink == CURSOR -> '_'
            ink == LETTER -> marks.letterAt(place)
            ink == OLD_LETTER -> oldMarks.letterAt(place)
            ink == DOT -> '·'
            else -> ' '
        }
    }
}
