package com.luis.kairos.core.designsystem

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.tween
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.luis.kairos.core.data.AppStyle
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.launch

/** Lo que responde al tocar: una sola cosa por elemento. */
internal enum class Touch {
    /** Botones con relleno: bajan a 0.97 y su sombra se acorta. */
    SHRINK,

    /** Tarjetas y filas que abren algo: cambian un poco de tono. */
    TONE,

    /** Botones de solo ícono o de texto: onda recortada a su forma. */
    RIPPLE,
}

/**
 * Superficie que se toca. Sin [onClick] es solo la superficie; con [flat], sin relieve. [ink] tiñe la respuesta y el foco.
 * En Terminal, los botones y las tarjetas responden todos igual: se hunden sobre su sombra, del color [edge]. Un campo ([flat] y [Touch.TONE]) y lo que no tiene fondo, no.
 */
@Composable
internal fun Modifier.pressable(
    shape: Shape,
    color: Color,
    touch: Touch,
    flat: Boolean = false,
    onClickLabel: String? = null,
    ink: Color = if (color == KairosTheme.colors.onSurface) KairosTheme.colors.inverseOnSurface else KairosTheme.colors.onSurface,
    onLongClickLabel: String? = null,
    onLongClick: (() -> Unit)? = null,
    edge: Color = KairosTheme.colors.outline,
    onClick: (() -> Unit)?,
): Modifier {
    if (onClick == null) return elevated(shape, color, edge = edge)
    val interaction = remember { MutableInteractionSource() }
    if (KairosTheme.style == AppStyle.TERMINAL && color != Color.Transparent && !(flat && touch == Touch.TONE)) {
        // Se toca su lugar y no la pieza, que se mueve: en la orilla, el dedo se quedaría fuera al hundirla.
        return combinedClickable(
            interaction,
            null,
            onClickLabel = onClickLabel,
            role = Role.Button,
            onLongClickLabel = onLongClickLabel,
            onLongClick = onLongClick,
            onClick = onClick,
        )
            .elevated(shape, color, rememberPress(interaction), edge)
            .indication(interaction, focusIndication(ink))
    }
    val press = if (touch == Touch.SHRINK) rememberPress(interaction) else null
    val indication = when (touch) {
        Touch.SHRINK -> focusIndication(ink)
        Touch.TONE -> toneIndication(ink)
        Touch.RIPPLE -> ripple(color = ink)
    }
    return then(if (press != null) Modifier.shrink(press) else Modifier)
        .then(if (flat) Modifier.panel(shape, color, edge) else Modifier.elevated(shape, color, press))
        .clip(shape)
        .combinedClickable(
            interaction,
            indication,
            onClickLabel = onClickLabel,
            role = Role.Button,
            onLongClickLabel = onLongClickLabel,
            onLongClick = onLongClick,
            onClick = onClick,
        )
}

/** De 0 a 1 mientras se toca. */
@Composable
internal fun rememberPress(interaction: InteractionSource): State<Float> {
    val press = remember { Animatable(0f) }
    val duration = if (KairosTheme.style == AppStyle.TERMINAL) KairosMotion.SINK else KairosMotion.PRESS
    LaunchedEffect(interaction, duration) { press.follow(interaction, duration) }
    return press.asState()
}

/** En Terminal, lo que se toca se hunde y no se encoge. */
@Composable
internal fun Modifier.shrink(press: State<Float>): Modifier = if (KairosTheme.style == AppStyle.TERMINAL) {
    this
} else {
    graphicsLayer {
        val scale = 1 - (1 - KairosMotion.PRESSED_SCALE) * press.value
        scaleX = scale
        scaleY = scale
    }
}

/** Un toque breve también se ve: al soltar termina de bajar y luego sube. Si se arrastra, vuelve de inmediato. */
private suspend fun Animatable<Float, AnimationVector1D>.follow(interaction: InteractionSource, duration: Int = KairosMotion.PRESS) {
    val spec = tween<Float>(duration, easing = KairosMotion.easeOut)
    interaction.interactions.filterIsInstance<PressInteraction>().collectLatest {
        if (it !is PressInteraction.Cancel) animateTo(1f, spec)
        if (it !is PressInteraction.Press) animateTo(0f, spec)
    }
}

/** Solo el foco del teclado: lo que se elige o se enciende ya responde con su propio cambio. */
@Composable
internal fun focusIndication(ink: Color = KairosTheme.colors.onSurface): IndicationNodeFactory = Tint(ink, press = false)

/** Aclara en oscuro y oscurece en claro. Con [bleed] sale de los lados, para una fila dentro de una tarjeta. */
@Composable
internal fun toneIndication(ink: Color = KairosTheme.colors.onSurface, bleed: Dp = 0.dp): IndicationNodeFactory =
    Tint(ink, press = true, bleed, if (bleed > 0.dp && KairosTheme.style != AppStyle.TERMINAL) 14.dp else 0.dp)

private data class Tint(val ink: Color, val press: Boolean, val bleed: Dp = 0.dp, val corner: Dp = 0.dp) : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode = TintNode(interactionSource, this)
}

private class TintNode(private val interaction: InteractionSource, private val tint: Tint) : Modifier.Node(), DrawModifierNode {
    private val press = Animatable(0f)
    private var focused by mutableStateOf(false)

    override fun onAttach() {
        if (tint.press) coroutineScope.launch { press.follow(interaction) }
        coroutineScope.launch {
            interaction.interactions.filterIsInstance<FocusInteraction>().collect { focused = it is FocusInteraction.Focus }
        }
    }

    // Debajo del contenido: cambia el fondo y no el texto.
    override fun ContentDrawScope.draw() {
        val alpha = PRESS_TINT * press.value + if (focused) FOCUS_TINT else 0f
        if (alpha > 0) {
            val bleed = tint.bleed.toPx()
            drawRoundRect(
                tint.ink.copy(alpha = alpha),
                Offset(-bleed, 0f),
                Size(size.width + 2 * bleed, size.height),
                CornerRadius(tint.corner.toPx()),
            )
        }
        drawContent()
    }
}

private const val PRESS_TINT = 0.08f
private const val FOCUS_TINT = 0.16f
