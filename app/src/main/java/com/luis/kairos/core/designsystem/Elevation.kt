package com.luis.kairos.core.designsystem

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.draw.innerShadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset

/**
 * Relieve suave: la luz viene de arriba a la izquierda. Es solo decoración: nada depende de que se vea.
 * Con [press], de 0 a 1, la superficie baja y su sombra se acorta.
 */
@Composable
fun Modifier.elevated(shape: Shape, color: Color, press: State<Float>? = null): Modifier {
    val relief = KairosTheme.colors.relief(color)
    return this
        .then(
            if (press == null) {
                Modifier.dropShadow(shape, Shadow(radius = 20.dp, color = relief.shade, offset = DpOffset(5.dp, 8.dp)))
            } else {
                Modifier.dropShadow(shape) {
                    radius = 20.dp.toPx()
                    this.color = relief.shade
                    offset = Offset(5.dp.toPx(), 8.dp.toPx()) * (1 - press.value / 2)
                }
            },
        )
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
