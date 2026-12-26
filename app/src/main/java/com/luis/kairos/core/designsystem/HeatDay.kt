package com.luis.kairos.core.designsystem

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.foundation.border
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.luis.kairos.core.data.AppStyle

private val LevelAlpha = listOf(0f, 0.3f, 0.55f, 0.78f, 1f)
private val TerminalAlpha = listOf(0f, 0.22f, 0.45f, 0.72f, 1f)

/** Los tonos del mapa de calor, del día vacío al más lleno. */
val HeatLevels = LevelAlpha.indices

@Composable
fun heatColor(level: Int): Color = with(KairosTheme.colors) {
    when {
        level == 0 -> surfaceContainerHigh
        KairosTheme.style == AppStyle.TERMINAL -> primaryBlock.copy(alpha = TerminalAlpha[level])
        else -> primary.copy(alpha = LevelAlpha[level])
    }
}

/**
 * Un día del mapa de calor. [light], de 0 a 1, es qué tan encendido va. En Terminal es un bloque de 12 × 7 píxeles
 * con la orilla gastada, siempre igual para el mismo [seed]; lo elegido lo marca [daySelector] desde fuera.
 */
@Composable
fun Modifier.heatDay(level: Int, seed: Int, light: () -> Float, selected: Boolean, today: Boolean): Modifier {
    val colors = KairosTheme.colors
    val empty = heatColor(0)
    val full = heatColor(level)
    val shown = { if (level == 0) 0f else light() }
    if (KairosTheme.style == AppStyle.TERMINAL) {
        val mark = colors.primary
        return drawWithCache {
            val inner = Path()
            val worn = Path()
            val pixel = size.width / BLOCK_COLUMNS
            val top = (size.height - pixel * BLOCK_ROWS) / 2
            for (row in 0 until BLOCK_ROWS) {
                for (column in 0 until BLOCK_COLUMNS) {
                    val x = pixel * column
                    val y = top + pixel * row
                    when (heatPixel(column, row, seed)) {
                        HeatPixel.NONE -> {}
                        HeatPixel.WORN -> worn.addRect(Rect(x, y, x + pixel, y + pixel))
                        HeatPixel.FULL -> inner.addRect(Rect(x, y, x + pixel, y + pixel))
                    }
                }
            }
            onDrawBehind {
                val on = shown()
                if (on < 1) {
                    drawPath(inner, empty, alpha = 1 - on)
                    drawPath(worn, empty, alpha = (1 - on) * 0.6f)
                }
                if (on > 0) {
                    // El tono ya trae su transparencia: `alpha` la multiplica.
                    drawPath(inner, full, alpha = on)
                    drawPath(worn, full, alpha = on * 0.72f)
                }
                if (today && !selected) brackets(Offset.Zero, size, mark)
            }
        }
    }
    val shape = KairosTheme.shapes.heatDay
    return clip(shape)
        .drawBehind {
            drawRect(empty, alpha = 1 - shown())
            drawRect(full, alpha = shown())
        }
        .then(
            when {
                selected -> Modifier.border(3.dp, colors.onSurface, shape)
                today -> Modifier.border(FocusBorder, colors.primary, shape)
                else -> Modifier
            },
        )
}

/** Un día que todavía no llega. */
@Composable
fun Modifier.heatFuture(): Modifier {
    val colors = KairosTheme.colors
    if (KairosTheme.style != AppStyle.TERMINAL) return border(1.dp, colors.surfaceContainerHigh, KairosTheme.shapes.heatDay)
    val dot = colors.onSurfaceVariant.copy(alpha = 0.6f).compositeOver(colors.surface)
    return drawBehind { drawRect(dot, center - Offset(1.dp.toPx(), 1.dp.toPx()), Size(2.dp.toPx(), 2.dp.toPx())) }
}

/** En Terminal, el `[ ]` que abraza el día elegido y se desliza al elegir otro. [place] es la esquina de su celda, que mide [cell]. */
@Composable
fun Modifier.daySelector(place: DpOffset?, cell: DpSize): Modifier {
    val color = KairosTheme.colors.onSurface
    val at = remember { Animatable(place ?: DpOffset.Zero, DpOffset.VectorConverter) }
    var shown by remember { mutableStateOf(place != null) }
    LaunchedEffect(place) {
        when {
            place == null -> shown = false
            // Al abrir la pantalla o elegir el primero ya está en su lugar.
            !shown -> {
                at.snapTo(place)
                shown = true
            }
            else -> at.animateTo(place, KairosMotion.travel())
        }
    }
    if (KairosTheme.style != AppStyle.TERMINAL) return this
    return drawWithContent {
        drawContent()
        if (shown && place != null) brackets(Offset(at.value.x.toPx(), at.value.y.toPx()), cell.toSize(), color)
    }
}

private const val BLOCK_COLUMNS = 12
private const val BLOCK_ROWS = 7

private val BracketGap = 2.dp
private val BracketStroke = 3.dp
private val BracketArm = 10.dp

/** `[ ]` alrededor del bloque de la celda en [place], que mide [cell], con la misma separación por los cuatro lados. */
private fun DrawScope.brackets(place: Offset, cell: Size, color: Color) {
    val stroke = BracketStroke.toPx()
    val room = BracketGap.toPx() + stroke
    val height = cell.width * BLOCK_ROWS / BLOCK_COLUMNS
    val left = place.x - room
    val top = place.y + (cell.height - height) / 2 - room
    val right = place.x + cell.width + room
    val bottom = place.y + (cell.height + height) / 2 + room
    val arm = BracketArm.toPx()
    listOf(left, right - stroke).forEach { drawRect(color, Offset(it, top), Size(stroke, bottom - top)) }
    listOf(left, right - arm).forEach { x -> listOf(top, bottom - stroke).forEach { y -> drawRect(color, Offset(x, y), Size(arm, stroke)) } }
}

internal enum class HeatPixel { NONE, WORN, FULL }

/** Sin las cuatro esquinas, y con algunos píxeles de la orilla más apagados. */
internal fun heatPixel(column: Int, row: Int, seed: Int): HeatPixel {
    val x = minOf(column, BLOCK_COLUMNS - 1 - column)
    val y = minOf(row, BLOCK_ROWS - 1 - row)
    return when {
        x + y < 1 -> HeatPixel.NONE
        (x + y < 3 || y < 1) && noise(column + seed * 17, row + seed * 5) < 0.42f -> HeatPixel.WORN
        else -> HeatPixel.FULL
    }
}
