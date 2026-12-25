package com.luis.kairos.core.designsystem

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.times
import androidx.compose.ui.util.lerp

/** El margen del bloque a los lados de su palabra, y lo que hay encima de él. */
private val WordMargin = 10.dp
private val WordTop = 20.dp

/**
 * La barra inferior de Terminal: solo palabras, y un bloque de acento que viaja a la elegida.
 * [marked] es dónde está el bloque y [active], la que se lee como elegida.
 */
@Composable
fun WordBar(words: List<String>, marked: Int, active: Int?, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val colors = KairosTheme.colors
    val position = rememberIndicator(marked)
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val style = KairosTheme.type.support.copy(fontWeight = FontWeight.Bold)
    val natural = words.map { with(density) { measurer.measure(shown(it), style, maxLines = 1).size.width.toDp() } }
    BoxWithConstraints(modifier) {
        // Las palabras van de orilla a orilla y se encogen todas igual si no caben. Cada una se toca hasta la mitad del espacio que la separa.
        val room = maxWidth - 2 * WordMargin * (words.size + 1)
        val total = natural.fold(0.dp, Dp::plus)
        val scale = (room / total).coerceAtMost(1f)
        val widths = natural.map { it * scale + 2 * WordMargin }
        val gap = (room - total * scale) / (words.size - 1)
        val starts = widths.runningFold(WordMargin) { x, width -> x + width + gap }
        val fitted = style.copy(fontSize = style.fontSize * scale)
        // Con letra grande, el bloque crece con ella.
        val tall = with(density) { (fitted.fontSize * 1.4f).toDp() + 14.dp }.coerceAtLeast(32.dp)
        Row(
            Modifier
                .drawBehind {
                    val from = position.value.toInt().coerceIn(words.indices)
                    val to = (from + 1).coerceAtMost(words.lastIndex)
                    val part = position.value - from
                    val start = lerp(starts[from].toPx(), starts[to].toPx(), part)
                    val width = lerp(widths[from].toPx(), widths[to].toPx(), part)
                    block(start, Size(width, tall.toPx()), colors.primaryBlock, if (colors.isLight) colors.outline else colors.primaryBlock, WordTop.toPx())
                }
                .offset(x = WordMargin - gap / 2)
                .selectableGroup(),
        ) {
            words.forEachIndexed { index, word ->
                Box(
                    Modifier
                        .requiredWidth(widths[index] + gap)
                        .height((WordTop + tall).coerceAtLeast(72.dp))
                        .selectable(index == active, role = Role.Tab) { onSelect(index) }
                        .padding(top = WordTop),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    FittedText(
                        word,
                        if (index == active) fitted else fitted.copy(fontWeight = FontWeight.Medium),
                        position.tint(index, colors.onPrimary, colors.onSurfaceVariant),
                        Modifier
                            .height(tall)
                            .wrapContentHeight(),
                    )
                }
            }
        }
    }
}
