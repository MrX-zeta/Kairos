package com.luis.kairos.core.designsystem

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp

/** Elevación por luz: sombra negra, relleno y un filo superior tenue. */
@Composable
fun Modifier.elevated(shape: Shape, color: Color): Modifier = this
    .dropShadow(shape, Shadow(radius = 20.dp, color = KairosTheme.colors.shadow, offset = DpOffset(0.dp, 8.dp)))
    .background(color, shape)
    .innerShadow(shape, Shadow(radius = 0.dp, color = KairosTheme.colors.edge, offset = DpOffset(0.dp, 1.dp)))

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
