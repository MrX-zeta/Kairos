package com.luis.kairos.core.designsystem

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorProducer
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.core.graphics.ColorUtils
import com.luis.kairos.core.data.AppTheme
import com.luis.kairos.core.data.Phase

/** Lo que avanza cada letra de JetBrains Mono, en partes de su tamaño. */
private const val ADVANCE = 0.6f

/** Alto de un renglón de la hoja, en anchos de letra: se ajusta al espacio sin separarse ni encimarse. */
private const val ROW_MIN = 1.5f
private const val ROW_MAX = 1.8f

/** A los lados de la hoja. */
private val SheetMargin = 10.dp

/** Caracteres de cada tramo de sesión. */
private const val SESSION_CELLS = 6

/** Cuando no hay materia, o su nombre no cabe en la cuadrícula. */
private const val NO_NAME = "kairos"

/**
 * Hoja de texto que se escribe sola: una letra por cada 1/1500 de la fase. [remainingMs] se lee al
 * dibujar. [subject] es la materia elegida; nulo mientras se lee, y vacío si no hay.
 */
@Composable
internal fun TerminalClock(
    phase: Phase,
    idle: Boolean,
    paused: Boolean,
    remainingMs: () -> Long,
    totalMs: Long,
    session: Int,
    sessions: Int,
    subject: String?,
    label: String,
    detail: String,
    next: String,
    modifier: Modifier = Modifier,
    onEnd: (() -> Unit)? = null,
) {
    val colors = KairosTheme.colors
    val type = KairosTheme.type.support.copy(fontFamily = JetBrainsMono)
    val motion = rememberClockMotion(phase, idle, paused, remainingMs, totalMs)
    val ink = motion.ink(colors.primaryText, colors.secondaryText, colors.onSurfaceVariant)
    val header = LocalTextStyle.current.merge(type.copy(fontWeight = FontWeight.Bold))
    Layout(
        listOf(
            {
                FlowRow(
                    Modifier
                        .fillMaxWidth()
                        .padding(start = 15.dp, top = 12.dp, end = 15.dp, bottom = 8.dp)
                        .clearAndSetSemantics {},
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    BasicText("> ${label.lowercase()}", style = header, color = ink)
                    if (session > 0) BasicText("$session/$sessions", style = header, color = ink)
                }
            },
            {
                SheetCanvas(
                    motion, phase, session, remainingMs, totalMs, subject,
                    Modifier.clockSemantics(remainingMs, label, detail, if (onEnd == null) next else ""),
                )
            },
            {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .background(colors.surface)
                        .padding(start = 20.dp, top = 18.dp, end = 20.dp, bottom = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Row(Modifier.offset(y = 4.dp).clearAndSetSemantics {}, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        repeat(sessions) {
                            TerminalBar({ cycleDone(phase, session, elapsedMarks(remainingMs(), totalMs)) - it }, SESSION_CELLS, ink, Modifier.weight(1f, fill = false))
                        }
                    }
                    if (onEnd == null) {
                        Text(
                            next.lowercase(),
                            Modifier
                                .clearAndSetSemantics {}
                                .padding(vertical = 14.dp),
                            color = colors.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            style = type.copy(fontSize = KairosTheme.type.data.fontSize, fontWeight = FontWeight.Normal),
                        )
                    } else {
                        EndButton({ colors.onSurface }, onEnd)
                    }
                }
            },
        ),
        modifier
            // En su propia capa: cada cambio dibuja solo el reloj, no la pantalla con sus sombras.
            .graphicsLayer()
            .background(colors.background)
            .border(2.dp, colors.outline)
            .padding(2.dp),
    ) { (top, sheet, bottom), constraints ->
        val loose = constraints.copy(minHeight = 0)
        val head = top.single().measure(loose)
        val foot = bottom.single().measure(loose)
        val shortest = ((constraints.maxWidth - 2 * SheetMargin.roundToPx()) / COLUMNS * ROW_MIN * ROWS).toInt()
        val height = (constraints.minHeight - head.height - foot.height).coerceAtLeast(shortest)
        val page = sheet.single().measure(Constraints.fixed(constraints.maxWidth, height))
        layout(constraints.maxWidth, head.height + height + foot.height) {
            head.placeRelative(0, 0)
            page.placeRelative(0, head.height)
            foot.placeRelative(0, head.height + height)
        }
    }
}

/** Las cifras de ahora, y lo último que se escribió en la fase que se dibuja. */
private class Written {
    var digits = SheetDigits(0)
    var done = 0
    var marks = emptyList<SheetMark>()
}

@Composable
private fun SheetCanvas(
    motion: ClockMotion,
    phase: Phase,
    session: Int,
    remainingMs: () -> Long,
    totalMs: Long,
    subject: String?,
    modifier: Modifier,
) {
    val colors = KairosTheme.colors
    val regular = rememberMonoPaint(FontWeight.Normal)
    val bold = rememberMonoPaint(FontWeight.ExtraBold)
    // `measureText` redondea hacia arriba y todos los nombres parecerían no caber.
    val name = remember(subject, regular) {
        subject?.let { name -> sheetName(name, NO_NAME) { regular.getRunAdvance(it, 0, it.length, 0, it.length, false, it.length) } }
    }
    val done by rememberUpdatedState({ placesWritten(remainingMs(), totalMs) })
    // Si se cambia de materia a la mitad, lo escrito se conserva.
    var marks by rememberSaveable(phase, session, stateSaver = MarksSaver) { mutableStateOf(emptyList()) }
    if (name != null) LaunchedEffect(name, phase, session) { snapshotFlow { done() }.collect { marks = marks.writing(name, it) } }
    val written = remember { Written() }
    val row = remember { SheetRow() }
    Canvas(modifier) {
        val seconds = (remainingMs() + 999) / 1000
        if (written.digits.seconds != seconds) written.digits = SheetDigits(seconds)
        // Mientras el cambio de fase espera su turno, la hoja sigue como estaba.
        val settled = motion.phase == phase
        if (settled && !motion.changing) {
            written.done = done()
            written.marks = marks
        }
        val sheet = Sheet(
            written.digits,
            if (settled) done() else written.done,
            if (settled) marks else written.marks,
            motion.entry.value,
            motion.change.value,
            written.done,
            written.marks,
        )
        val resting = motion.phase != Phase.FOCUS
        val now = if (resting) colors.secondaryText else colors.primaryText
        val before = if (resting) colors.primaryText else colors.secondaryText
        val dim = motion.pause.value * 0.6f
        val base = colors.background
        val inks = IntArray(SCRAMBLED + MESS_TONES)
        inks[DOT] = mix(base, colors.onSurfaceVariant, 0.42f)
        inks[LETTER] = mix(base, now, 0.52f - dim * 0.38f)
        inks[OLD_LETTER] = mix(base, before, 0.52f - dim * 0.38f)
        inks[CURSOR] = mix(colors.onSurface, colors.onSurfaceVariant, dim)
        inks[DIGIT] = mix(colors.onSurface, colors.onSurfaceVariant, dim * 0.5f)
        inks[OLD_DIGIT] = inks[DIGIT]
        repeat(MESS_TONES) { inks[SCRAMBLED + it] = mix(base, now, 0.4f + 0.5f * it / (MESS_TONES - 1)) }
        drawSheet(sheet, row, inks, mix(base, now, 0.42f - dim * 0.35f), mix(base, before, 0.42f - dim * 0.35f), regular, bold)
    }
}

private class SheetRow {
    val chars = CharArray(COLUMNS)
    val inks = IntArray(COLUMNS)
}

/** Por renglón y por color, no letra por letra. */
private fun DrawScope.drawSheet(sheet: Sheet, row: SheetRow, inks: IntArray, block: Int, oldBlock: Int, regular: Paint, bold: Paint) {
    val left = SheetMargin.toPx()
    val cell = (size.width - 2 * left) / COLUMNS
    val line = minOf(size.height / ROWS, cell * ROW_MAX)
    val top = (size.height - line * ROWS) / 2
    regular.textSize = cell / ADVANCE
    bold.textSize = cell / ADVANCE
    val baseline = line / 2 - (regular.ascent() + regular.descent()) / 2
    repeat(ROWS) { index ->
        sheet.fill(index, row.chars, row.inks)
        val y = top + index * line
        var from = 0
        while (from < COLUMNS) {
            val ink = row.inks[from]
            var to = from + 1
            while (to < COLUMNS && row.inks[to] == ink) to++
            if (ink != BLANK) {
                val x = left + from * cell
                val digit = ink == DIGIT || ink == OLD_DIGIT
                if (digit) {
                    drawRect(
                        Color(if (ink == DIGIT) block else oldBlock),
                        Offset(x, y),
                        Size((to - from) * cell + 1, line + 1),
                    )
                }
                val paint = if (digit || ink == CURSOR) bold else regular
                paint.color = inks[ink]
                drawIntoCanvas { it.nativeCanvas.drawText(row.chars, from, to - from, x, y + baseline, paint) }
            }
            from = to
        }
    }
}

/** `[####··]`: [part] va de 0 a 1 y se lee al dibujar. */
@Composable
internal fun TerminalBar(part: () -> Float, cells: Int, color: ColorProducer, modifier: Modifier = Modifier) {
    val frame = KairosTheme.colors.onSurfaceVariant.toArgb()
    val regular = rememberMonoPaint(FontWeight.Normal)
    val bold = rememberMonoPaint(FontWeight.ExtraBold)
    Canvas(modifier.widthIn(max = BarCell * (cells + 2)).fillMaxWidth().height(20.dp)) {
        val cell = size.width / (cells + 2)
        val filled = (part() * cells + 0.001f).toInt().coerceIn(0, cells)
        regular.textSize = cell / ADVANCE
        bold.textSize = cell / ADVANCE
        regular.color = frame
        bold.color = color().toArgb()
        val y = size.height / 2 - (regular.ascent() + regular.descent()) / 2
        drawIntoCanvas {
            val canvas = it.nativeCanvas
            canvas.drawText("[", 0f, y, regular)
            canvas.drawText("#".repeat(filled), cell, y, bold)
            canvas.drawText("·".repeat(cells - filled) + "]", cell * (1 + filled), y, regular)
        }
    }
}

private val BarCell = 9.dp

/** Para dibujar JetBrains Mono en su cuadrícula: con posiciones exactas, sin ajustarlas al pixel. */
@Composable
private fun rememberMonoPaint(weight: FontWeight): Paint {
    val typeface by LocalFontFamilyResolver.current.resolve(JetBrainsMono, weight)
    return remember(typeface) {
        Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG or Paint.LINEAR_TEXT_FLAG).also { it.typeface = typeface as Typeface }
    }
}

private fun mix(from: Color, to: Color, part: Float) = ColorUtils.blendARGB(from.toArgb(), to.toArgb(), part)

private val MarksSaver = listSaver<List<SheetMark>, Any>(
    save = { marks -> marks.flatMap { listOf(it.place, it.name) } },
    restore = { saved -> saved.chunked(2) { (place, name) -> SheetMark(place as Int, name as String) } },
)

@Preview
@Composable
private fun TerminalClockPreview() = KairosTheme(AppTheme.AMBER) {
    TerminalClock(Phase.FOCUS, false, false, { 1_104_000 }, 1_500_000, 2, 4, "Bases de datos", "Concentración", "", "Después, descanso de 5 minutos")
}

@Preview
@Composable
private fun TerminalClockPausedPreview() = KairosTheme(AppTheme.MINT, light = true) {
    TerminalClock(Phase.FOCUS, false, true, { 1_104_000 }, 1_500_000, 2, 4, "", "En pausa", "", "", onEnd = {})
}
