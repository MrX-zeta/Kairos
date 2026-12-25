package com.luis.kairos.core.designsystem

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.draw.innerShadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import com.luis.kairos.core.data.AppStyle

/**
 * Relieve suave: la luz viene de arriba a la izquierda. Es solo decoración: nada depende de que se vea.
 * Con [press], de 0 a 1, la superficie baja y su sombra se acorta.
 * En Terminal es un borde de 2 dp de color [edge] y, con [press], una sombra dura sobre la que se hunde.
 */
@Composable
fun Modifier.elevated(shape: Shape, color: Color, press: State<Float>? = null, edge: Color = KairosTheme.colors.outline): Modifier {
    if (KairosTheme.style == AppStyle.TERMINAL) {
        if (press == null) return panel(shape, color, edge)
        return this
            .drawBehind { drawRect(edge, Offset(HardShadow.toPx(), HardShadow.toPx()), size) }
            .graphicsLayer {
                translationX = HardShadow.toPx() * press.value
                translationY = translationX
            }
            .panel(shape, color, edge)
    }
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

private val HardShadow = 4.dp

/** Superficie plana: un campo, unas pestañas o algo dentro de una tarjeta. En Terminal lleva su borde. */
@Composable
internal fun Modifier.panel(shape: Shape, color: Color, edge: Color = KairosTheme.colors.outline): Modifier {
    if (KairosTheme.style != AppStyle.TERMINAL || color == Color.Transparent) return background(color, shape)
    val colors = KairosTheme.colors
    val block = colors.block(color)
    // En oscuro, un bloque de acento ya se distingue sin borde.
    val bare = !colors.isLight && block.luminance() > BLOCK_LUMINANCE
    // Detrás del contenido: el título de una tarjeta se dibuja sobre el borde.
    return drawBehind { block(0f, size, block, if (bare) block else edge) }
}

private const val BLOCK_LUMINANCE = 0.08f

/** Relleno, un acento va vivo también en claro. */
private fun ColorScheme.block(accent: Color): Color = when (accent) {
    primary -> primaryBlock
    secondary -> secondaryBlock
    tertiary -> tertiaryBlock
    else -> accent
}

/** El borde de lo que en los demás estilos no lleva. */
internal val edge: Color
    @Composable @ReadOnlyComposable get() = if (KairosTheme.style == AppStyle.TERMINAL) KairosTheme.colors.outline else Color.Transparent

/** El borde de lo elegido entre varios colores. En Terminal todos llevan ya el de su tinta [ink] y lo elegido va en `texto`. */
@Composable
internal fun Modifier.chosen(ink: Color, shape: Shape): Modifier =
    if (KairosTheme.style == AppStyle.TERMINAL) border(3.dp, KairosTheme.colors.onSurface, shape) else border(FocusBorder, ink, shape)

/**
 * Lo que baja el borde de una tarjeta con [onBorder] para que su título quepa encima. Va antes de la superficie.
 * Con letra grande, el título se queda dentro.
 */
@Composable
internal fun Modifier.titleRoom(room: Dp = 8.dp): Modifier =
    if (KairosTheme.style == AppStyle.TERMINAL && !KairosTheme.largeFont) padding(top = room) else this

/** En Terminal, el título de una tarjeta de color [card] va sobre su borde, que está [top] más arriba, y lo abre a su paso. */
@Composable
internal fun Modifier.onBorder(top: Dp, card: Color): Modifier {
    val block = with(KairosTheme.colors) { card == primary || card == secondary || card == tertiary }
    if (KairosTheme.style != AppStyle.TERMINAL || KairosTheme.largeFont || block) return this
    return layout { measurable, constraints ->
        val title = measurable.measure(constraints)
        layout(title.width, title.height) { title.place(0, (FocusBorder / 2 - top).roundToPx() - title.height / 2) }
    }.drawBehind {
        val air = 4.dp.toPx()
        // Un píxel de más por lado: si el borde no cae exacto, no asoma.
        val line = FocusBorder.toPx() + 2
        drawRect(card, Offset(-air, (size.height - line) / 2), Size(size.width + 2 * air, line))
    }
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
