package com.luis.kairos.core.designsystem

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.draw.innerShadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset

/** Relieve suave: la luz viene de arriba a la izquierda. Es solo decoración: nada depende de que se vea. */
@Composable
fun Modifier.elevated(shape: Shape, color: Color): Modifier {
    val relief = KairosTheme.colors.relief(color)
    return this
        .dropShadow(shape, Shadow(radius = 20.dp, color = relief.shade, offset = DpOffset(5.dp, 8.dp)))
        .dropShadow(shape, Shadow(radius = 10.dp, color = relief.light, offset = DpOffset((-3).dp, (-3).dp)))
        .background(color, shape)
        .innerShadow(shape, Shadow(radius = 1.dp, color = relief.innerLight, offset = DpOffset(1.dp, 1.dp)))
        .innerShadow(shape, Shadow(radius = 6.dp, color = relief.innerShade, offset = DpOffset((-2).dp, (-3).dp)))
}

/**
 * Como `verticalScroll`, pero empieza 8 dp más arriba, bajo el encabezado, sin mover el contenido:
 * si no, se cortaría la luz de la primera tarjeta.
 */
internal fun Modifier.reliefScroll(state: ScrollState): Modifier = this
    .layout { measurable, constraints ->
        val extra = ReliefRoom.roundToPx()
        val placeable = measurable.measure(constraints.offset(vertical = extra))
        layout(placeable.width, placeable.height - extra) { placeable.place(0, -extra) }
    }
    .verticalScroll(state)
    .padding(top = ReliefRoom)

private val ReliefRoom = 8.dp

/** Superficie que baja a 0.97 mientras se toca. Sin [onClick] es solo la superficie; con [flat], sin sombra. */
@Composable
internal fun Modifier.pressable(
    shape: Shape,
    color: Color,
    flat: Boolean = false,
    onClickLabel: String? = null,
    onClick: (() -> Unit)?,
): Modifier {
    if (onClick == null) return elevated(shape, color)
    val interaction = remember { MutableInteractionSource() }
    return pressScale(interaction)
        .then(if (flat) Modifier.background(color, shape) else Modifier.elevated(shape, color))
        .clip(shape)
        .clickable(interaction, LocalIndication.current, onClickLabel = onClickLabel, role = Role.Button, onClick = onClick)
}

@Composable
internal fun Modifier.pressScale(interaction: InteractionSource): Modifier {
    val pressed by interaction.collectIsPressedAsState()
    val scale = animateFloatAsState(
        if (pressed) KairosMotion.PRESSED_SCALE else 1f,
        tween(KairosMotion.PRESS, easing = KairosMotion.easeOut),
    )
    return graphicsLayer {
        scaleX = scale.value
        scaleY = scale.value
    }
}
