package com.luis.kairos.core.designsystem

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.material3.Text as MaterialText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import com.luis.kairos.core.data.AppStyle

/** Cuántas veces se ha entrado al destino que se ve. Las pantallas de detalle no lo cambian: cada una se abre de nuevo. */
val LocalArrival = compositionLocalOf { 0 }

private const val PROMPT = "> "

/**
 * El título de una pantalla. En Terminal se escribe letra por letra al entrar; su lugar está apartado desde el principio
 * y TalkBack lo lee completo. Con [prompt] empieza con `>`: sin él, su ícono ya ocupa ese lugar.
 */
@Composable
fun KairosTitle(text: String, style: TextStyle, modifier: Modifier = Modifier, prompt: Boolean = false) {
    val colors = KairosTheme.colors
    val titled = modifier.semantics { heading() }
    // En todos los estilos, para que cambiar de estilo no vuelva a escribir lo que ya se vio.
    val arrival = LocalArrival.current
    var seen by rememberSaveable { mutableIntStateOf(-1) }
    val typing = remember { Animatable(if (seen == arrival) TITLE_READY else 0f) }
    val terminal = KairosTheme.style == AppStyle.TERMINAL
    LaunchedEffect(arrival) {
        if (seen == arrival) return@LaunchedEffect
        seen = arrival
        if (terminal) {
            typing.snapTo(0f)
            val end = titleMs(text.length)
            typing.animateTo(end, tween(end.toInt(), easing = LinearEasing))
        }
        typing.snapTo(TITLE_READY)
    }
    if (!terminal) {
        Text(text, titled, color = colors.onSurface, style = style)
        return
    }
    val accent = colors.primaryText
    val name = shown(text)
    val before = if (prompt) PROMPT.length else 0
    val written = buildAnnotatedString {
        if (prompt) withStyle(SpanStyle(color = accent)) { append(PROMPT) }
        append(name)
    }
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    // Solo se redibuja al cambiar de letra o al parpadear, no en cada cuadro.
    val letters by remember(text) { derivedStateOf { typedLetters(text.length, typing.value) } }
    val cursor by remember(text) { derivedStateOf { cursorOn(text.length, typing.value) } }
    MaterialText(
        written,
        titled
            .spoken(text)
            .graphicsLayer()
            .drawWithContent { layout?.let { typed(it, before + letters, cursor, accent) } },
        color = colors.onSurface,
        onTextLayout = { layout = it },
        style = style,
    )
}

/** Las primeras [count] letras y, si está, el cursor en el lugar de la que sigue. */
private fun ContentDrawScope.typed(layout: TextLayoutResult, count: Int, cursor: Boolean, color: Color) {
    val length = layout.layoutInput.text.length
    val at = count.coerceAtMost(length)
    val line = layout.getLineForOffset(at)
    val top = layout.getLineTop(line)
    val x = layout.getHorizontalPosition(at, usePrimaryDirection = true)
    if (at == length) {
        drawContent()
    } else {
        clipRect(bottom = top) { this@typed.drawContent() }
        clipRect(right = x, top = top, bottom = layout.getLineBottom(line)) { this@typed.drawContent() }
    }
    if (cursor) {
        val em = layout.layoutInput.style.fontSize.toPx()
        drawRect(color, Offset(x, layout.getLineBaseline(line) + em * 0.06f), Size(em * 0.6f, em * 0.1f))
    }
}

/** Cuando ya está escrito y sin cursor. */
internal const val TITLE_READY = Float.MAX_VALUE

private fun letterMs(length: Int) = minOf(KairosMotion.TITLE_LETTER.toFloat(), KairosMotion.TITLE_MAX / length.coerceAtLeast(1).toFloat())

/** Lo que dura todo: las letras y los dos parpadeos del cursor. */
internal fun titleMs(length: Int): Float = letterMs(length) * length + 3 * KairosMotion.CURSOR_BLINK

internal fun typedLetters(length: Int, ms: Float): Int = (ms / letterMs(length) + 0.001f).toInt().coerceAtMost(length)

/** Fijo mientras se escribe; después se apaga y vuelve una vez, y se va. */
internal fun cursorOn(length: Int, ms: Float): Boolean {
    if (ms >= titleMs(length)) return false
    val after = ms - letterMs(length) * length
    return after < 0 || (after / KairosMotion.CURSOR_BLINK).toInt() % 2 == 0
}
