package com.luis.kairos.core.designsystem

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorProducer
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.luis.kairos.R
import com.luis.kairos.core.data.AppStyle
import com.luis.kairos.core.data.AppTheme
import com.luis.kairos.core.data.Phase
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

internal const val MARKS = 100
private const val MINUTE_MS = 60_000L

/** Lado de la carátula en Figma; sus radios y trazos se escalan desde aquí. */
internal const val FACE = 340f

/** El texto cabe dentro del anillo de marcas. */
private const val FACE_TEXT = 0.72f

private const val CELL_OFF = 0.2f

/**
 * El cronómetro, como lo dibuja cada estilo. [remainingMs] se lee al dibujar. [session] es la que
 * corre o, en un descanso, la que acaba de terminar, de [sessions]. [subject] es la materia elegida:
 * nulo mientras se lee, y vacío si no hay. Con [still] no se mueve solo. Con [onEnd], el botón de
 * terminar ocupa el lugar de [next].
 */
@Composable
fun SessionClock(
    phase: Phase,
    idle: Boolean,
    paused: Boolean,
    remainingMs: () -> Long,
    totalMs: Long,
    session: Int,
    sessions: Int,
    subject: String?,
    label: String,
    shortDetail: String,
    detail: String,
    next: String,
    modifier: Modifier = Modifier,
    onEnd: (() -> Unit)? = null,
    still: Boolean = false,
) = when (KairosTheme.style) {
    AppStyle.KAIROS -> KairosClock(phase, paused, remainingMs, totalMs, session, label, detail, next, modifier, sessions, onEnd)
    AppStyle.CESIUM -> CesiumClock(phase, paused, remainingMs, totalMs, label, shortDetail, detail, next, modifier, onEnd)
    AppStyle.TERMINAL -> TerminalClock(phase, idle, paused, remainingMs, totalMs, session, sessions, subject, label, detail, next, modifier, onEnd)
    AppStyle.LANTERN -> LanternClock(phase, idle, paused, remainingMs, totalMs, session, sessions, label, detail, next, modifier, onEnd, still)
}

/**
 * Carátula de 100 marcas que se apagan conforme pasa el tiempo.
 *
 * [remainingMs] se lee al dibujar, así que cada segundo solo se rehace el texto. [session] es la
 * que corre o, en un descanso, la que acaba de terminar. Con [onEnd], el botón de terminar
 * ocupa el lugar de [next].
 */
@Composable
internal fun KairosClock(
    phase: Phase,
    paused: Boolean,
    remainingMs: () -> Long,
    totalMs: Long,
    session: Int,
    label: String,
    detail: String,
    next: String,
    modifier: Modifier = Modifier,
    sessions: Int = 4,
    onEnd: (() -> Unit)? = null,
) {
    val colors = KairosTheme.colors
    val type = KairosTheme.type
    val tone = rememberPhaseTone(phase, paused)
    val accent = tone.color(colors.primary, colors.secondary, colors.onSurfaceVariant)
    val labelColor = tone.color(colors.primaryText, colors.secondaryText, colors.onSurfaceVariant)
    val elapsed = rememberElapsedMarks(phase, remainingMs, totalMs)
    Column(
        modifier
            .elevated(KairosTheme.shapes.clock, colors.surface)
            .padding(start = 20.dp, top = 20.dp, end = 20.dp, bottom = 10.dp),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .widthIn(max = FACE.dp)
                .fillMaxWidth()
                .aspectRatio(1f)
                .clockSemantics(remainingMs, label, detail, if (onEnd == null) next else ""),
            contentAlignment = Alignment.Center,
        ) {
            Dial(elapsed, accent)
            Column(
                Modifier.fillMaxWidth(FACE_TEXT),
                verticalArrangement = Arrangement.spacedBy(2.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Con letra grande bajan hasta donde el anillo se angosta: sin este margen pisan las marcas.
                val inside = Modifier.padding(horizontal = if (KairosTheme.largeFont) 20.dp else 0.dp)
                FittedText(label, type.body.copy(fontWeight = FontWeight.Medium), labelColor, inside)
                ClockTime(remainingMs, type.clockKairos, { colors.onSurface })
                FittedText(detail, type.support.copy(fontWeight = FontWeight.Normal), colors.onSurfaceVariant, inside)
            }
        }
        Column(
            Modifier.padding(top = KairosTheme.spacing.betweenSections),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Cycle(phase, session, sessions, elapsed, accent)
            // Los márgenes del texto son los del botón: al pausar, nada se mueve.
            if (onEnd == null) {
                Text(
                    next,
                    Modifier
                        .clearAndSetSemantics {}
                        .padding(vertical = 14.dp),
                    color = colors.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    style = type.support,
                )
            } else {
                EndButton({ colors.onSurface }, onEnd)
            }
        }
    }
}

/**
 * Bloque de color con una celda por minuto. [remainingMs] se lee al dibujar. Solo se ve [shortDetail];
 * TalkBack lee en su lugar [detail] y [next], como en [KairosClock]. Con [onEnd], el botón de terminar
 * ocupa el lugar de los minutos.
 */
@Composable
internal fun CesiumClock(
    phase: Phase,
    paused: Boolean,
    remainingMs: () -> Long,
    totalMs: Long,
    label: String,
    shortDetail: String,
    detail: String,
    next: String,
    modifier: Modifier = Modifier,
    onEnd: (() -> Unit)? = null,
) {
    val colors = KairosTheme.colors
    val type = KairosTheme.type
    val tone = rememberPhaseTone(phase, paused)
    val block = tone.color(
        colors.primaryBlock,
        colors.secondaryBlock,
        colors.paused(colors.primaryBlock),
        colors.paused(colors.secondaryBlock),
    )
    val ink = tone.color(colors.onPrimary, colors.onPrimary, colors.onSurface)
    val minutes = totalMinutes(totalMs)
    val done by remember(remainingMs, totalMs) { derivedStateOf { elapsedMinutes(remainingMs(), totalMs) } }
    Column(
        modifier
            .clip(KairosTheme.shapes.card)
            .drawBehind { drawRect(block()) }
            .padding(start = 20.dp, top = 20.dp, end = 20.dp, bottom = 6.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        FlowRow(Modifier.fillMaxWidth().clearAndSetSemantics {}, horizontalArrangement = Arrangement.SpaceBetween) {
            InkText(label, ink, type.clockStatus)
            InkText(shortDetail, ink, type.clockStatus)
        }
        ClockTime(
            remainingMs,
            type.clockCesium,
            ink,
            Modifier
                .clockSemantics(remainingMs, label, detail, if (onEnd == null) next else "")
                .padding(vertical = KairosTheme.spacing.betweenSections),
        )
        Column {
            MinuteCells(done, minutes, ink)
            if (onEnd == null) {
                InkText(
                    pluralStringResource(R.plurals.clock_minutes, minutes, done, minutes),
                    ink,
                    type.support,
                    Modifier
                        .clearAndSetSemantics {}
                        .padding(vertical = 14.dp),
                )
            } else {
                EndButton(ink, onEnd)
            }
        }
    }
}

@Composable
internal fun EndButton(color: ColorProducer, onClick: () -> Unit) {
    Box(
        Modifier
            .heightIn(min = KairosTheme.spacing.minTouch)
            .pressable(KairosTheme.shapes.control, Color.Transparent, Touch.RIPPLE, flat = true, onClick = onClick)
            .padding(vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        InkText(
            stringResource(R.string.timer_end),
            color,
            KairosTheme.type.support.copy(fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center),
        )
    }
}

/** Texto con el color leído al dibujar. */
@Composable
private fun InkText(text: String, color: ColorProducer, style: TextStyle, modifier: Modifier = Modifier) =
    BasicText(shown(text), modifier.spoken(text), style = LocalTextStyle.current.merge(style), color = color)

/** Cuánto de descanso y cuánto de pausa lleva el reloj. Son partes y no colores: al cambiar de tema, cambia con todo lo demás. */
private class PhaseTone(private val rest: State<Float>, private val pause: State<Float>) {
    fun color(focus: Color, resting: Color, paused: Color, pausedRest: Color = paused) = ColorProducer {
        lerp(lerp(focus, resting, rest.value), lerp(paused, pausedRest, rest.value), pause.value)
    }
}

/** La fase cambia sola y se toma su tiempo; la pausa responde a un toque y es casi inmediata. */
@Composable
private fun rememberPhaseTone(phase: Phase, paused: Boolean): PhaseTone {
    val rest = animateFloatAsState(if (phase == Phase.FOCUS) 0f else 1f, tween(KairosMotion.PHASE_CHANGE, easing = KairosMotion.easeOut))
    val pause = animateFloatAsState(if (paused) 1f else 0f, tween(KairosMotion.ICON_SWAP, easing = KairosMotion.easeOut))
    return remember(rest, pause) { PhaseTone(rest, pause) }
}

/** Marcas transcurridas. Al cambiar de fase recorre la carátula; después sigue al tiempo tal cual. */
@Composable
internal fun rememberElapsedMarks(phase: Phase, remainingMs: () -> Long, totalMs: Long): State<Float> {
    val current by rememberUpdatedState({ elapsedMarks(remainingMs(), totalMs) })
    val marks = remember { Animatable(current()) }
    LaunchedEffect(phase) {
        marks.animateTo(current(), tween(KairosMotion.PHASE_CHANGE, easing = KairosMotion.easeOut))
        snapshotFlow { current() }.collect { marks.snapTo(it) }
    }
    return marks.asState()
}

@Composable
private fun Dial(elapsed: State<Float>, lit: ColorProducer) {
    val unlit = KairosTheme.colors.surfaceContainerHigh
    val hand = KairosTheme.colors.onSurface
    val off by remember { derivedStateOf { elapsed.value.toInt() } }
    // Entre un entero y el siguiente se apaga una marca: así van una por una y se pueden interrumpir.
    val faded = animateFloatAsState(off.toFloat(), tween(KairosMotion.MARK_FADE, easing = KairosMotion.easeOut))
    Canvas(Modifier.fillMaxSize()) {
        val unit = size.minDimension / FACE
        val on = lit()
        drawMarks(center, unit) { lerp(on, unlit, (faded.value - it).coerceIn(0f, 1f)) }
        drawRay(center, unit, elapsed.value, 126f..166f, 6f, hand)
    }
}

/** Las 100 marcas de la carátula. [unit] es el tamaño de una de sus [FACE] partes. */
internal fun DrawScope.drawMarks(center: Offset, unit: Float, color: (Int) -> Color) = repeat(MARKS) {
    val long = it % 4 == 0
    drawRay(center, unit, it.toFloat(), (if (long) 142f else 152f)..164f, if (long) 3.5f else 2f, color(it))
}

/** Una marca o la manecilla: la marca 0 va arriba y la 25, a la derecha. */
internal fun DrawScope.drawRay(center: Offset, unit: Float, mark: Float, reach: ClosedRange<Float>, width: Float, color: Color) {
    val angle = mark / MARKS * 2 * PI.toFloat()
    val direction = Offset(sin(angle), -cos(angle)) * unit
    drawLine(color, center + direction * reach.start, center + direction * reach.endInclusive, width * unit, StrokeCap.Round)
}

/** Las sesiones que lleva el ciclo, con la parte de la que corre. [marks] va de 0 a 100. */
internal fun cycleDone(phase: Phase, session: Int, marks: Float): Float =
    if (phase == Phase.FOCUS) session - 1 + marks / MARKS else session.toFloat()

/** Las sesiones antes del descanso largo, un tramo por cada una. [point] dibuja algo en la punta del que va a la mitad. */
@Composable
internal fun Cycle(
    phase: Phase,
    session: Int,
    sessions: Int,
    elapsed: State<Float>,
    accent: ColorProducer,
    track: Color = KairosTheme.colors.surfaceContainerHigh,
    point: DrawScope.(Offset) -> Unit = {},
) {
    Canvas(Modifier.graphicsLayer().size(width = 52.dp * sessions - 8.dp, height = 6.dp)) {
        val done = cycleDone(phase, session, elapsed.value)
        val width = 44.dp.toPx()
        val radius = CornerRadius(size.height / 2)
        repeat(sessions) {
            val start = Offset(it * (width + 8.dp.toPx()), 0f)
            drawRoundRect(track, start, Size(width, size.height), radius)
            val part = (done - it).coerceIn(0f, 1f)
            if (part > 0f) drawRoundRect(accent(), start, Size(width * part, size.height), radius)
            if (part > 0f && part < 1f) point(start + Offset(width * part, size.height / 2))
        }
    }
}

@Composable
private fun MinuteCells(done: Int, minutes: Int, ink: ColorProducer) {
    val filled = animateFloatAsState(done.toFloat(), tween(KairosMotion.MARK_FADE, easing = KairosMotion.easeOut))
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(32.dp),
    ) {
        // 4 dp como en Figma; con 50 minutos se reduce para que la celda siga siendo más ancha que el hueco.
        val gap = minOf(4.dp.toPx(), size.width / minutes * 0.3f)
        val cell = Size((size.width - gap * (minutes - 1)) / minutes, size.height)
        repeat(minutes) {
            drawRoundRect(
                ink(),
                Offset(it * (cell.width + gap), 0f),
                cell,
                CornerRadius(3.dp.toPx()),
                alpha = lerp(CELL_OFF, 1f, (filled.value - it).coerceIn(0f, 1f)),
            )
        }
    }
}

@Composable
private fun ClockTime(remainingMs: () -> Long, style: TextStyle, color: ColorProducer, modifier: Modifier = Modifier) {
    val time by remember(remainingMs) { derivedStateOf { formatClock(remainingMs()) } }
    FittedText(time, style, color, modifier)
}

/** Un solo nodo para TalkBack, por minutos: con segundos hablaría sin parar. */
@Composable
internal fun Modifier.clockSemantics(remainingMs: () -> Long, label: String, vararg details: String): Modifier {
    val minutes by remember(remainingMs) { derivedStateOf { totalMinutes(remainingMs()) } }
    val left = pluralStringResource(R.plurals.clock_remaining, minutes, minutes)
    return clearAndSetSemantics { contentDescription = listOf(label, left, *details).filter(String::isNotEmpty).joinToString(". ") }
}

private fun elapsedMs(remainingMs: Long, totalMs: Long) = totalMs - remainingMs.coerceIn(0, totalMs)

/** De 0 a 100. La parte entera son las marcas apagadas. */
internal fun elapsedMarks(remainingMs: Long, totalMs: Long): Float =
    if (totalMs <= 0) 0f else (elapsedMs(remainingMs, totalMs) * MARKS.toDouble() / totalMs).toFloat()

internal fun elapsedMinutes(remainingMs: Long, totalMs: Long): Int = (elapsedMs(remainingMs, totalMs) / MINUTE_MS).toInt()

/** Un minuto empezado cuenta completo. */
internal fun totalMinutes(ms: Long): Int = ((ms.coerceAtLeast(0) + MINUTE_MS - 1) / MINUTE_MS).toInt()

/** Redondea hacia arriba: arranca en 25:00 y llega a 0:00 justo al terminar. */
internal fun formatClock(ms: Long): String {
    val seconds = (ms.coerceAtLeast(0) + 999) / 1000
    return "${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}"
}

@Preview
@Composable
private fun KairosClockPreview() = KairosTheme {
    KairosClock(Phase.FOCUS, false, { 1_104_000 }, 1_500_000, 2, "Concentración", "Sesión 2 de 4", "Después, descanso de 5 minutos")
}

@Preview
@Composable
private fun KairosClockBreakPreview() = KairosTheme {
    KairosClock(Phase.SHORT_BREAK, false, { 220_000 }, 300_000, 2, "Descanso", "Terminaste la sesión 2", "Después, sesión 3 de 4")
}

@Preview
@Composable
private fun KairosClockPausedPreview() = KairosTheme {
    KairosClock(Phase.FOCUS, true, { 1_104_000 }, 1_500_000, 2, "En pausa", "Sesión 2 de 4", "", onEnd = {})
}

@Preview
@Composable
private fun CesiumClockPreview() = KairosTheme(AppTheme.BLUE_LINE) {
    CesiumClock(Phase.FOCUS, false, { 1_104_000 }, 1_500_000, "Concentración", "2 de 4", "Sesión 2 de 4", "Después, descanso de 5 minutos")
}

@Preview
@Composable
private fun CesiumClockBreakPreview() = KairosTheme(AppTheme.BLUE_LINE) {
    CesiumClock(Phase.SHORT_BREAK, false, { 220_000 }, 300_000, "Descanso", "5 min", "Terminaste la sesión 2", "Después, sesión 3 de 4")
}

@Preview
@Composable
private fun CesiumClockPausedPreview() = KairosTheme(AppTheme.BLUE_LINE) {
    CesiumClock(Phase.FOCUS, true, { 1_104_000 }, 1_500_000, "En pausa", "2 de 4", "Sesión 2 de 4", "", onEnd = {})
}
