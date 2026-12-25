package com.luis.kairos.core.designsystem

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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.luis.kairos.core.data.AppStyle
import com.luis.kairos.core.data.AppTheme
import kotlin.math.PI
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
    val figure = remember(style) {
        when (style) {
            AppStyle.KAIROS, AppStyle.TERMINAL, AppStyle.LANTERN -> Globe
            AppStyle.CESIUM -> Cube()
        }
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

/** Un globo de puntos que gira, con un barrido de luz: cada punto se enciende al paso y se apaga despacio. */
internal object Globe : Orb {
    private const val ROWS = 7
    private const val PER_ROW = 13
    private const val DOT = 0.042f
    private const val ROTATION = 14_000L
    private val tiltCos = cos(0.38f)
    private val tiltSin = sin(0.38f)

    /** De 0 a 1, según lo cerca que esté la luz de esa longitud. */
    fun light(longitude: Float, time: Long): Float {
        val ahead = (longitude - (time % SWEEP) / SWEEP.toFloat() * HALF).mod(HALF)
        return max(1 - ahead / 0.3f, 1 - (HALF - ahead) / 1.7f).coerceIn(0f, 1f)
    }

    override fun DrawScope.draw(time: Long, color: Color) {
        val radius = size.width * RADIUS
        val rotation = (time % ROTATION) / ROTATION.toFloat() * TURN
        repeat(ROWS) { row ->
            val latitude = -HALF / 2 + (row + 0.5f) / ROWS * HALF
            val ring = cos(latitude)
            val dots = (PER_ROW * ring).roundToInt().coerceAtLeast(3)
            repeat(dots) { dot ->
                val longitude = dot * TURN / dots + rotation
                val flatY = sin(latitude)
                val flatZ = ring * cos(longitude)
                val z = flatY * tiltSin + flatZ * tiltCos
                if (z < -0.05f) return@repeat
                val light = light(longitude, time)
                drawCircle(
                    color,
                    size.width * DOT * (0.55f + 0.45f * z) * (1 + 0.35f * light),
                    center + Offset(ring * sin(longitude), flatY * tiltCos - flatZ * tiltSin) * radius,
                    (0.3f + 0.7f * light) * depth(z),
                )
            }
        }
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
