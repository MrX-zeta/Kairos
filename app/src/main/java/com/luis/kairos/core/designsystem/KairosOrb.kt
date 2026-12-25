package com.luis.kairos.core.designsystem

import android.graphics.Paint
import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.luis.kairos.core.data.AppStyle
import com.luis.kairos.core.data.AppTheme
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan
import kotlinx.coroutines.flow.collectLatest

/** El momento en que se queda con las animaciones desactivadas. */
private const val STILL = 1_200L
private const val SPEED = 1.3f

private const val HALF = PI.toFloat()
private const val TURN = 2 * HALF

/** Del centro a la orilla, en partes del lienzo. */
private const val RADIUS = 0.46f

/** Lo que pasa mientras Gemini lee, con la figura de cada estilo. Es adorno: el texto va al lado. */
@Composable
fun KairosOrb(modifier: Modifier = Modifier) {
    val style = KairosTheme.style
    val color = KairosTheme.colors.primaryText
    val figure = when (style) {
        AppStyle.KAIROS -> Globe.Dots
        AppStyle.CESIUM -> remember { Cube() }
        AppStyle.TERMINAL -> rememberMonoPaint(FontWeight.Bold).let { remember(it) { Letters(it) } }
        AppStyle.LANTERN -> Globe.Cells
    }
    var time by remember { mutableLongStateOf(STILL) }
    LaunchedEffect(Unit) {
        val scale = coroutineContext[MotionDurationScale]
        snapshotFlow { scale?.scaleFactor == 0f }.collectLatest { still ->
            time = STILL
            if (still) return@collectLatest
            val start = withInfiniteAnimationFrameMillis { it }
            while (true) withInfiniteAnimationFrameMillis { time = STILL + ((it - start) * SPEED).toLong() }
        }
    }
    // Con su propia capa, cada cuadro redibuja solo esto.
    Canvas(modifier.size(32.dp).graphicsLayer()) { with(figure) { draw(time, color) } }
}

internal fun interface Orb {
    fun DrawScope.draw(time: Long, color: Color)
}

private const val SWEEP = 3_600L

/** El barrido de luz de los globos: de 0 a 1, según lo cerca que esté de esa longitud. Cada parte se enciende al paso y se apaga despacio. */
internal fun sweep(longitude: Float, time: Long): Float {
    val ahead = (longitude - (time % SWEEP) / SWEEP.toFloat() * HALF).mod(HALF)
    return max(1 - ahead / 0.3f, 1 - (HALF - ahead) / 1.7f).coerceIn(0f, 1f)
}

/** Un globo que gira, de puntos o de celdas. [dot] es la mitad de cada uno, en partes del lienzo. */
internal class Globe private constructor(private val rows: Int, private val perRow: Int, private val dot: Float, private val square: Boolean) : Orb {
    override fun DrawScope.draw(time: Long, color: Color) {
        val radius = size.width * RADIUS
        val rotation = (time % ROTATION) / ROTATION.toFloat() * TURN
        repeat(rows) { row ->
            val latitude = -HALF / 2 + (row + 0.5f) / rows * HALF
            val ring = cos(latitude)
            val dots = (perRow * ring).roundToInt().coerceAtLeast(3)
            repeat(dots) { index ->
                val longitude = index * TURN / dots + rotation
                val flatY = sin(latitude)
                val flatZ = ring * cos(longitude)
                val z = flatY * tiltSin + flatZ * tiltCos
                if (z < -0.05f) return@repeat
                val light = sweep(longitude, time)
                val half = size.width * dot * (0.55f + 0.45f * z) * (1 + 0.35f * light)
                val place = center + Offset(ring * sin(longitude), flatY * tiltCos - flatZ * tiltSin) * radius
                val alpha = (0.3f + 0.7f * light) * depth(z)
                if (square) drawRect(color, place - Offset(half, half), Size(half * 2, half * 2), alpha) else drawCircle(color, half, place, alpha)
            }
        }
    }

    companion object {
        private const val ROTATION = 14_000L
        private val tiltCos = cos(0.38f)
        private val tiltSin = sin(0.38f)

        val Dots = Globe(rows = 7, perRow = 13, dot = 0.042f, square = false)
        val Cells = Globe(rows = 5, perRow = 9, dot = 0.06f, square = true)
    }
}

/** El mismo barrido, escrito: el globo no gira, cambian sus letras. */
internal class Letters(private val paint: Paint) : Orb {
    override fun DrawScope.draw(time: Long, color: Color) {
        val side = size.width * 0.96f
        val cell = side / SIDE
        val step = time / STEP_MS * STEP_MS
        paint.color = color.toArgb()
        paint.textSize = cell * 1.35f
        paint.textAlign = Paint.Align.CENTER
        val baseline = cell * 0.05f - (paint.ascent() + paint.descent()) / 2
        drawIntoCanvas { canvas ->
            repeat(SIDE) { row ->
                val y = (row + 0.5f) / SIDE * 2 - 1
                repeat(SIDE) { column ->
                    val x = (column + 0.5f) / SIDE * 2 - 1
                    if (x * x + y * y > 1) return@repeat
                    val light = sweep(atan2(x, sqrt(1 - x * x - y * y)), step)
                    paint.alpha = ((0.3f + 0.7f * light) * 255).roundToInt()
                    val place = center + Offset(x, y) * (side / 2)
                    canvas.nativeCanvas.drawText(letter(light), place.x, place.y + baseline, paint)
                }
            }
        }
    }

    internal companion object {
        private const val SIDE = 7

        /** Cambia a saltos, como una terminal. */
        private const val STEP_MS = 110L

        fun letter(light: Float) = if (light > 0.66f) "#" else if (light > 0.3f) "+" else "·"
    }
}

/** Un cubo de Rubik redondo: se revuelve, se resuelve y descansa. */
internal class Cube : Orb {
    /** [layer] es -1, 0 o 1 sobre el eje [axis]. */
    private class Move(val axis: Int, val layer: Int, val way: Int)

    /** Las celdas en el cubo, tres números por cada una: dicen en qué capa va. */
    private val cells = FloatArray(COUNT * 3)

    /** Las mismas en la esfera. */
    private val round = FloatArray(COUNT * 3)
    private val turnedCells = FloatArray(COUNT * 3)
    internal val turned = FloatArray(COUNT * 3)
    private val moving = BooleanArray(COUNT)

    init {
        repeat(COUNT) { cell ->
            val face = cell / (SIDE * SIDE)
            val place = cell % (SIDE * SIDE)
            val axis = face / 2
            cells[cell * 3 + axis] = if (face % 2 == 0) -1f else 1f
            cells[cell * 3 + (axis + 1) % 3] = (place % SIDE + 0.5f) / SIDE * 2 - 1
            cells[cell * 3 + (axis + 2) % 3] = (place / SIDE + 0.5f) / SIDE * 2 - 1
            val bent = FloatArray(3) { tan(cells[cell * 3 + it] * HALF / 4) }
            val length = sqrt(bent.fold(0f) { sum, value -> sum + value * value })
            repeat(3) { round[cell * 3 + it] = bent[it] / length }
        }
    }

    /** Deja en [turned] cómo va el cubo y devuelve cuánto resalta la capa que gira. */
    internal fun turn(time: Long): Float {
        cells.copyInto(turnedCells)
        round.copyInto(turned)
        moving.fill(false)
        val now = time % CYCLE
        val current = (now / MOVE_MS).toInt()
        val part = ease(((now - current * MOVE_MS) / (MOVE_MS * 0.72f)).coerceIn(0f, 1f))
        for (index in 0..current.coerceAtMost(moves.lastIndex)) {
            val move = moves[index]
            val angle = move.way * HALF / 2 * if (index == current) part else 1f
            val cos = cos(angle)
            val sin = sin(angle)
            repeat(COUNT) { cell ->
                if ((turnedCells[cell * 3 + move.axis] * 1.45f).roundToInt() != move.layer) return@repeat
                if (index == current) moving[cell] = true
                rotate(turnedCells, cell, move.axis, cos, sin)
                rotate(turned, cell, move.axis, cos, sin)
            }
        }
        return if (current <= moves.lastIndex) sin(HALF * part) else 0f
    }

    override fun DrawScope.draw(time: Long, color: Color) {
        val glow = turn(time)
        val spin = (time % ROTATION) / ROTATION.toFloat() * TURN
        val spinCos = cos(spin)
        val spinSin = sin(spin)
        repeat(COUNT) { cell ->
            rotate(turned, cell, 1, spinCos, spinSin)
            rotate(turned, cell, 0, tiltCos, tiltSin)
            val z = turned[cell * 3 + 2]
            if (z < -0.05f) return@repeat
            val light = if (moving[cell]) glow else 0f
            val half = size.width * DOT * (0.55f + 0.45f * z) * (1 + 0.18f * light)
            drawRect(
                color,
                center + Offset(turned[cell * 3], turned[cell * 3 + 1]) * (size.width * RADIUS) - Offset(half, half),
                Size(half * 2, half * 2),
                (0.5f + 0.42f * light) * depth(z),
            )
        }
    }

    private fun rotate(points: FloatArray, cell: Int, axis: Int, cos: Float, sin: Float) {
        val a = cell * 3 + (axis + 1) % 3
        val b = cell * 3 + (axis + 2) % 3
        val old = points[a]
        points[a] = old * cos - points[b] * sin
        points[b] = old * sin + points[b] * cos
    }

    internal companion object {
        private const val SIDE = 3
        private const val COUNT = 6 * SIDE * SIDE
        private const val DOT = 0.064f
        private const val ROTATION = 16_000L
        private const val MOVE_MS = 850L
        private val tiltCos = cos(0.5f)
        private val tiltSin = sin(0.5f)

        /** Seis giros y luego los mismos al revés: siempre termina resuelto. */
        private val moves = listOf(Move(1, 1, 1), Move(0, -1, 1), Move(2, 1, -1), Move(1, -1, -1), Move(0, 1, 1), Move(2, 0, 1))
            .let { moves -> moves + moves.asReversed().map { Move(it.axis, it.layer, -it.way) } }

        /** Resuelto, descansa un momento. */
        internal val SOLVED_AT = moves.size * MOVE_MS
        internal val CYCLE = SOLVED_AT + 900

        private fun ease(x: Float) = if (x < 0.5f) 4 * x * x * x else 1 - (2 - 2 * x).pow(3) / 2
    }
}

/** Lo del frente se ve más que lo de la orilla. */
private fun depth(z: Float) = 0.4f + 0.6f * (z * 1.8f).coerceIn(0f, 1f)

@Preview
@Composable
private fun KairosOrbPreview() = Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    AppTheme.entries.distinctBy { it.style }.forEach { KairosTheme(it) { KairosOrb() } }
}
