package com.luis.kairos.core.designsystem

import android.graphics.Canvas
import android.graphics.Paint
import android.os.Build
import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.foundation.Canvas as ComposeCanvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.FloatState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorProducer
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import androidx.compose.ui.util.lerp
import com.luis.kairos.core.data.AppTheme
import com.luis.kairos.core.data.Phase
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlinx.coroutines.flow.collectLatest

internal const val CURVES = 25
internal const val CURVE_STEPS = 120

/** El ancho del reloj en Figma: todas sus medidas son partes de este. */
private const val LANTERN_WIDTH = 380f

/** Lo más bajo que puede ser el dibujo sin que se corten las cifras, y a qué altura va su centro. */
private const val LANTERN_SHORTEST = 300f
private const val LANTERN_CENTER = 200f / 393f

/** Donde va el punto de luz, arriba a la derecha. */
private const val SPOT_ANGLE = -1.03f

/** El grosor de las curvas que resaltan, y lo que engorda cada una al pasarle la onda. */
internal const val CURVE_WIDTH = 2.4f
private const val WAVE_WIDTH = 1.6f

/**
 * Dónde va cada punto de las curvas, desde el centro. La curva 0 es la de afuera. Ondulan con tres olas de
 * 9, 13 y 17 s que no coinciden, así que no se nota un ciclo. Lo que no cambia se calcula una sola vez.
 */
internal class LanternCurves {
    private val across = FloatArray(CURVE_STEPS + 1) { cos(angle(it)) }
    private val down = FloatArray(CURVE_STEPS + 1) { 0.98f * sin(angle(it)) }
    private val still = FloatArray(CURVES * (CURVE_STEPS + 1))

    /** Cada ola en ese punto, como su parte de seno y de coseno. */
    private val waves = FloatArray(still.size * 6)
    private val reach = FloatArray(still.size)

    init {
        repeat(CURVES) { curve ->
            val far = 1 - curve / (CURVES - 1f)
            repeat(CURVE_STEPS + 1) { step ->
                val angle = angle(step)
                val at = index(curve, step)
                still[at] = (120 + 150 * far) * (
                    1 + (0.02f + 0.09f * far) * sin(2 * angle + 0.7f) +
                        (0.015f + 0.07f * far) * sin(3 * angle + 2.1f) +
                        0.035f * far * sin(5 * angle + 0.4f)
                    )
                val wide = 2 + 8 * far
                wave(at * 6, 0.45f * wide, 2 * angle - far * 1.6f)
                wave(at * 6 + 2, 0.35f * wide, 3 * angle + far * 1.1f + 1.3f)
                wave(at * 6 + 4, 0.2f * wide, angle + far * 0.8f + 4)
            }
        }
    }

    private fun wave(at: Int, height: Float, start: Float) {
        waves[at] = height * sin(start)
        waves[at + 1] = height * cos(start)
    }

    /**
     * Las lleva a como van tras [drift] segundos. [calm], de 0 a 1, achica el vaivén: en una pantalla
     * ancha el dibujo crece, pero su velocidad no.
     */
    fun move(drift: Float, calm: Float = 1f) {
        val cosA = calm * cos(drift * 0.7f)
        val sinA = calm * sin(drift * 0.7f)
        val cosB = calm * cos(drift * -0.485f)
        val sinB = calm * sin(drift * -0.485f)
        val cosC = calm * cos(drift * 0.36f)
        val sinC = calm * sin(drift * 0.36f)
        for (at in reach.indices) {
            val wave = at * 6
            reach[at] = still[at] +
                waves[wave] * cosA + waves[wave + 1] * sinA +
                waves[wave + 2] * cosB + waves[wave + 3] * sinB +
                waves[wave + 4] * cosC + waves[wave + 5] * sinC
        }
    }

    fun point(curve: Int, step: Int): Offset = reach[index(curve, step)].let { Offset(it * across[step], it * down[step]) }

    /** Donde va el punto de luz en esa curva. */
    fun spot(curve: Int): Offset = point(curve, CURVE_STEPS)

    private fun index(curve: Int, step: Int) = curve * (CURVE_STEPS + 1) + step

    /** Después de la vuelta completa va el ángulo del punto de luz. */
    private fun angle(step: Int) = if (step == CURVE_STEPS) SPOT_ANGLE else step * 2 * PI.toFloat() / CURVE_STEPS
}

/**
 * Las curvas como una sola malla de tri�ngulos. Como 25 trazos, Android rellena en cada cuadro una m�scara
 * casi del tama�o de la pantalla por curva, y el reloj gasta m�s de diez veces lo que el de Kairos.
 * A lo ancho lleva cuatro puntos: los dos de afuera, transparentes, suavizan el borde en un pixel.
 */
internal class CurveMesh {
    val places = FloatArray(CURVES * CURVE_STEPS * 8)
    private val inks = IntArray(places.size / 2)
    private val order = ShortArray(CURVES * CURVE_STEPS * 18)
    private val paint by lazy { Paint() }

    init {
        var at = 0
        repeat(CURVES * CURVE_STEPS) {
            val here = it * 4
            val next = (it - it % CURVE_STEPS + (it + 1) % CURVE_STEPS) * 4
            repeat(3) { band ->
                for (corner in intArrayOf(here, next, here + 1, here + 1, next, next + 1)) order[at++] = (corner + band).toShort()
            }
        }
    }

    /** Traza la curva [curve], cerrada, por los puntos de [point]. */
    fun trace(curve: Int, width: Float, color: Color, point: (Int) -> Offset) {
        val clear = color.copy(alpha = 0f).toArgb()
        val full = color.toArgb()
        var before = point(CURVE_STEPS - 1)
        var here = point(0)
        repeat(CURVE_STEPS) { step ->
            val next = point((step + 1) % CURVE_STEPS)
            val along = next - before
            val side = Offset(-along.y, along.x) / along.getDistance()
            repeat(4) { corner ->
                val reach = (width / 2 + if (corner == 0 || corner == 3) 0.5f else -0.5f) * if (corner < 2) -1 else 1
                val at = (curve * CURVE_STEPS + step) * 4 + corner
                places[at * 2] = here.x + side.x * reach
                places[at * 2 + 1] = here.y + side.y * reach
                inks[at] = if (corner == 0 || corner == 3) clear else full
            }
            before = here
            here = next
        }
    }

    fun draw(canvas: Canvas) =
        canvas.drawVertices(Canvas.VertexMode.TRIANGLES, places.size, places, 0, null, 0, inks, 0, order, 0, order.size, paint)
}

private fun easeOut(x: Float): Float = 1 - (1 - x.coerceIn(0f, 1f)).let { it * it * it }

/** De 0 a 1 y de regreso cada 4 segundos. */
private fun breath(drift: Float) = 0.5f - 0.5f * cos(drift * PI.toFloat() / 2)

/** Un segundo: el resplandor va a la mitad cuando nada se mueve. */
private const val AT_REST = 1f

/** El vaivén va a 30 cuadros por segundo: a 6 dp por segundo se ve igual que a 60 y gasta la mitad. Un tirón no lo adelanta. */
private const val SHORTEST_FRAME = 0.03f
private const val LONGEST_FRAME = 0.06f

/**
 * Una luz en la oscuridad: 25 curvas que se apagan de afuera hacia adentro, una por cada 1/25 de la fase.
 * [remainingMs] se lee al dibujar. Con [still] no ondula.
 */
@Composable
internal fun LanternClock(
    phase: Phase,
    idle: Boolean,
    paused: Boolean,
    remainingMs: () -> Long,
    totalMs: Long,
    session: Int,
    sessions: Int,
    label: String,
    detail: String,
    next: String,
    modifier: Modifier = Modifier,
    onEnd: (() -> Unit)? = null,
    still: Boolean = false,
) {
    val colors = KairosTheme.colors
    val type = KairosTheme.type
    val motion = rememberClockMotion(phase, idle, paused, remainingMs, totalMs)
    val drift = rememberDrift(motion, running = !idle && !paused && !still)
    val ink = motion.ink(colors.primary, colors.secondary, colors.onSurfaceVariant)
    val spot = if (colors.isLight) ink else ColorProducer { lerp(colors.onSurface, colors.onSurfaceVariant, motion.pause.value) }
    Layout(
        {
            Curves(
                motion, phase, drift, remainingMs, totalMs, ink, spot,
                Modifier.clockSemantics(remainingMs, label, detail, if (onEnd == null) next else ""),
            )
            FittedText(
                label.uppercase(),
                type.clockStatus,
                motion.ink(colors.primaryText, colors.secondaryText, colors.onSurfaceVariant),
                Modifier.clearAndSetSemantics {},
            )
            Digits(remainingMs, type.symbol, colors.onSurface)
            FittedText(detail, type.support.copy(fontWeight = FontWeight.Normal), colors.onSurfaceVariant, Modifier.clearAndSetSemantics {})
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(colors.surfaceContainerHigh)
                    .padding(start = 20.dp, top = 31.dp, end = 20.dp, bottom = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Cycle(phase, session, sessions, rememberElapsedMarks(phase, remainingMs, totalMs), ink, colors.onSurfaceVariant.copy(alpha = 0.24f)) { tip ->
                    val breath = breath(drift.floatValue)
                    drawGlow(ink(), tip, (11 + 5 * breath).dp.toPx(), (0.45f + 0.35f * breath) * (1 - 0.8f * motion.pause.value))
                    drawCircle(spot(), 4.dp.toPx(), tip)
                }
                // Mide lo mismo que el botón: al pausar, nada se mueve.
                if (onEnd == null) {
                    Text(
                        next,
                        Modifier
                            .clearAndSetSemantics {}
                            .heightIn(min = KairosTheme.spacing.minTouch)
                            .wrapContentHeight()
                            .padding(vertical = 14.dp),
                        color = colors.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        style = type.support.copy(fontWeight = FontWeight.Normal),
                    )
                } else {
                    EndButton({ colors.onSurface }, onEnd)
                }
            }
        },
        modifier
            .elevated(KairosTheme.shapes.clock, colors.surface)
            .clip(KairosTheme.shapes.clock),
    ) { (curves, title, digits, text, legend), constraints ->
        val width = constraints.maxWidth
        val unit = width / LANTERN_WIDTH
        val foot = legend.measure(constraints.copy(minHeight = 0))
        val height = (constraints.minHeight - foot.height).coerceAtLeast((LANTERN_SHORTEST * unit).toInt())
        val page = curves.measure(Constraints.fixed(width, height))
        // Lo que mide la curva de adentro a la altura de cada texto: con letra grande se encogen, no la pisan.
        val head = title.measure(Constraints(maxWidth = (150 * unit).toInt()))
        val time = digits.measure(Constraints.fixed((220 * unit).toInt(), (DIGIT_SIZE * unit).toInt()))
        val under = text.measure(Constraints(maxWidth = (170 * unit).toInt()))
        layout(width, height + foot.height) {
            val center = height * LANTERN_CENTER
            page.place(0, 0)
            head.place((width - head.width) / 2, (center - 74 * unit - head.height / 2f).toInt())
            time.place((width - time.width) / 2, (center - 4 * unit - time.height / 2f).toInt())
            under.place((width - under.width) / 2, (center + 62 * unit - under.height / 2f).toInt())
            foot.place(0, height)
        }
    }
}

/** Los segundos que lleva ondulando. Avanza solo mientras [running] y Android no quite las animaciones, y en pausa frena. */
@Composable
private fun rememberDrift(motion: ClockMotion, running: Boolean): FloatState {
    val drift = remember { mutableFloatStateOf(AT_REST) }
    val current by rememberUpdatedState(running)
    LaunchedEffect(Unit) {
        val scale = coroutineContext[MotionDurationScale]
        snapshotFlow { scale?.scaleFactor != 0f && (current || motion.pause.value in 0.001f..0.999f) }.collectLatest { moving ->
            if (!moving) return@collectLatest
            var last = withInfiniteAnimationFrameNanos { it }
            while (true) withInfiniteAnimationFrameNanos {
                val seconds = (it - last) / 1e9f
                if (seconds >= SHORTEST_FRAME) {
                    last = it
                    drift.floatValue += seconds.coerceAtMost(LONGEST_FRAME) * (1 - motion.pause.value)
                }
            }
        }
    }
    return drift
}

@Composable
private fun Curves(
    motion: ClockMotion,
    phase: Phase,
    drift: FloatState,
    remainingMs: () -> Long,
    totalMs: Long,
    ink: ColorProducer,
    spot: ColorProducer,
    modifier: Modifier,
) {
    val colors = KairosTheme.colors
    val curves = remember { LanternCurves() }
    val path = remember { Path() }
    val mesh = remember { CurveMesh() }
    // Mientras el cambio de fase espera su turno, la luz sigue como estaba.
    val shown = remember { floatArrayOf(0f) }
    // Con su propia capa, cada cuadro redibuja solo esto.
    ComposeCanvas(modifier.graphicsLayer { clip = true }) {
        if (motion.phase == phase) shown[0] = elapsedMarks(remainingMs(), totalMs) / MARKS
        val gone = shown[0] * CURVES
        val unit = size.width / LANTERN_WIDTH
        val middle = Offset(size.width / 2, size.height * LANTERN_CENTER)
        val (now, before) = if (motion.phase == Phase.FOCUS) colors.primary to colors.secondary else colors.secondary to colors.primary
        val change = motion.change.value
        val entry = motion.entry.value
        val pause = motion.pause.value
        val seconds = drift.floatValue
        val light = lerp(before, now, easeOut(change))

        val reach = ((270 - 150 * shown[0]) * easeOut(entry)).coerceAtLeast(80f)
        drawRect(
            Brush.radialGradient(60 / reach to light, 1f to light.copy(alpha = 0f), center = middle, radius = reach * unit),
            alpha = 0.26f * (1 - pause * 0.75f),
        )

        curves.move(seconds, calm = (density / unit).coerceAtMost(1f))
        fun trace(curve: Int) {
            path.rewind()
            repeat(CURVE_STEPS) {
                val point = middle + curves.point(curve, it) * unit
                if (it == 0) path.moveTo(point.x, point.y) else path.lineTo(point.x, point.y)
            }
            path.close()
        }
        trace(CURVES - 1)
        drawPath(path, lerp(colors.lit(light), colors.surface, pause * 0.82f))
        repeat(CURVES) { curve ->
            val off = ((gone - curve) * 5 - 4).coerceIn(0f, 1f)
            val wave = (change * 1.9f - (CURVES - 1f - curve) / CURVES * 0.9f).coerceIn(0f, 1f)
            val bump = if (motion.changing) sin(wave * PI.toFloat()) else 0f
            val strong = curve % 5 == 4
            val lit = (if (strong) 1f else 0.55f) * (0.62f + 0.38f * curve / (CURVES - 1))
            val color = (if (off > 0.5f) colors.onSurfaceVariant else lerp(lerp(before, now, wave), colors.onSurfaceVariant, pause))
                .copy(alpha = (easeOut(entry * 2 - curve.toFloat() / CURVES) * (lerp(lit, 0.2f, off) + bump * 0.4f) * (1 - pause * 0.55f)).coerceIn(0f, 1f))
            val width = ((if (strong) CURVE_WIDTH else 1.3f) + bump * WAVE_WIDTH) * unit
            if (meshes) {
                mesh.trace(curve, width, color) { middle + curves.point(curve, it) * unit }
            } else {
                trace(curve)
                drawPath(path, color, style = Stroke(width))
            }
        }
        if (meshes) mesh.draw(drawContext.canvas.nativeCanvas)

        val at = gone.coerceIn(0f, CURVES - 1f)
        val from = floor(at).toInt()
        val point = middle + lerp(
            curves.spot(from),
            curves.spot(minOf(from + 1, CURVES - 1)),
            easeOut((at - from) * 5 - 4),
        ) * unit
        val place = point.copy(y = point.y.coerceAtLeast(22 * unit))
        val breath = breath(seconds)
        val seen = easeOut(entry * 2 - 1)
        drawGlow(ink(), place, (20 + 10 * breath) * unit, (0.4f + 0.45f * breath) * seen * (1 - pause * 0.7f))
        drawCircle(spot(), 6 * unit, place, seen)
    }
}

/** Android 9 no dibuja mallas en pantalla: ah� las curvas van como trazos. */
private val meshes = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q

private fun lerp(a: Offset, b: Offset, part: Float) = a + (b - a) * part

/** Un degradado y no un difuminado: se dibuja en cada cuadro. */
internal fun DrawScope.drawGlow(color: Color, center: Offset, radius: Float, alpha: Float) =
    drawCircle(Brush.radialGradient(listOf(color, color.copy(alpha = 0f)), center, radius), radius, center, alpha)

/** El tamaño de las cifras, y el lugar fijo de cada una y de los dos puntos, en partes de él. */
private const val DIGIT_SIZE = 102f
private const val DIGIT_SLOT = 0.475f
private const val COLON_SLOT = 0.24f

/** Cada cifra en el centro de su espacio: la letra no las trae del mismo ancho. */
@Composable
private fun Digits(remainingMs: () -> Long, style: TextStyle, color: Color) {
    val measurer = rememberTextMeasurer(cacheSize = 11)
    ComposeCanvas(Modifier.graphicsLayer().clearAndSetSemantics {}) {
        val time = formatClock(remainingMs())
        val face = style.copy(color = color, fontSize = size.height.toSp())
        val slots = time.map { size.height * if (it == ':') COLON_SLOT else DIGIT_SLOT }
        var x = (size.width - slots.sum()) / 2
        time.forEachIndexed { index, char ->
            val glyph = measurer.measure(char.toString(), face)
            val rise = if (char == ':') size.height * 0.05f else 0f
            drawText(glyph, topLeft = Offset(x + (slots[index] - glyph.size.width) / 2, (size.height - glyph.size.height) / 2 - rise))
            x += slots[index]
        }
    }
}

@Preview
@Composable
private fun LanternClockPreview() = KairosTheme(AppTheme.WILL) {
    LanternClock(Phase.FOCUS, false, false, { 1_104_000 }, 1_500_000, 2, 4, "Concentración", "Sesión 2 de 4", "Después, descanso de 5 minutos")
}

@Preview
@Composable
private fun LanternClockBreakPreview() = KairosTheme(AppTheme.FEAR, light = true) {
    LanternClock(Phase.SHORT_BREAK, false, false, { 220_000 }, 300_000, 2, 4, "Descanso", "Terminaste la sesión 2", "Después, sesión 3 de 4")
}

@Preview
@Composable
private fun LanternClockPausedPreview() = KairosTheme(AppTheme.HOPE) {
    LanternClock(Phase.FOCUS, false, true, { 1_104_000 }, 1_500_000, 2, 4, "En pausa", "Sesión 2 de 4", "", onEnd = {})
}
