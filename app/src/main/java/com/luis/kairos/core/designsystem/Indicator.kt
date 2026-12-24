package com.luis.kairos.core.designsystem

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorProducer
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.abs

/** Dónde va el indicador, contado en opciones. La primera vez ya está en su lugar. */
@Composable
internal fun rememberIndicator(selected: Int): State<Float> = animateFloatAsState(selected.toFloat(), KairosMotion.travel(0.001f))

/** El color de la opción [index] mientras el indicador llega o se va. */
internal fun State<Float>.tint(index: Int, chosen: Color, other: Color) =
    ColorProducer { lerp(chosen, other, abs(value - index).coerceAtMost(1f)) }

/** [count] opciones del mismo ancho con un solo indicador debajo. [slot] es el fondo de cada una, si lleva. */
internal fun Modifier.indicator(position: State<Float>, count: Int, gap: Dp, shape: Shape, color: Color, slot: Color = Color.Transparent) =
    drawBehind {
        val cell = Size((size.width - gap.toPx() * (count - 1)) / count, size.height)
        val step = cell.width + gap.toPx()
        if (slot != Color.Transparent) repeat(count) { cell(it * step, cell, shape, slot) }
        cell(position.value * step, cell, shape, color)
    }

private fun DrawScope.cell(start: Float, cell: Size, shape: Shape, color: Color) {
    val left = if (layoutDirection == LayoutDirection.Ltr) start else size.width - start - cell.width
    translate(left) { drawOutline(shape.createOutline(cell, layoutDirection, this), color) }
}
