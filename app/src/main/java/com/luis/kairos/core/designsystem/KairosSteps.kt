package com.luis.kairos.core.designsystem

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luis.kairos.R

/** Lo que ocupan cada paso y el aire entre dos: en 380 dp, los centros quedan en 56, 190 y 324. */
private const val STEP = 112f
private const val GAP = 22f

/** Los pasos de un formulario largo. Los hechos, antes de [current], se tocan para volver a ellos. */
@Composable
fun KairosSteps(names: List<String>, current: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val colors = KairosTheme.colors
    val track = colors.onSurfaceVariant.copy(alpha = 0.35f)
    // Crece con la letra: el número va dentro.
    val circle = with(LocalDensity.current) { 28.sp.toDp() }
    val done by animateFloatAsState(current.toFloat(), KairosMotion.travel())
    val spoken = names.mapIndexed { index, name -> stringResource(R.string.study_step_spoken, index + 1, names.size, name) }
    Row(
        modifier
            .fillMaxWidth()
            // Al cambiar de paso, TalkBack dice cuál es.
            .semantics { paneTitle = spoken[current] }
            .drawBehind {
                val unit = size.width / (STEP * names.size + GAP * (names.size - 1))
                val y = circle.toPx() / 2
                val margin = y + 8.dp.toPx()
                repeat(names.size - 1) { index ->
                    val start = (STEP / 2 + (STEP + GAP) * index) * unit + margin
                    val end = (STEP / 2 + (STEP + GAP) * (index + 1)) * unit - margin
                    if (end <= start) return@repeat
                    val filled = start + (end - start) * (done - index).coerceIn(0f, 1f)
                    drawLine(track, Offset(filled, y), Offset(end, y), 2.dp.toPx())
                    drawLine(colors.primary, Offset(start, y), Offset(filled, y), 2.dp.toPx())
                }
            },
    ) {
        names.forEachIndexed { index, name ->
            if (index > 0) Spacer(Modifier.weight(GAP))
            Column(
                Modifier
                    .weight(STEP)
                    .heightIn(min = 52.dp)
                    .semantics(mergeDescendants = true) {
                        contentDescription = spoken[index]
                        if (index == current) selected = true
                    }
                    .then(
                        if (index < current) {
                            // Con letra grande el nombre llega a las orillas, y unas esquinas redondas lo recortarían.
                            Modifier.pressable(
                                if (KairosTheme.largeFont) RectangleShape else KairosTheme.shapes.control,
                                Color.Transparent,
                                Touch.RIPPLE,
                                flat = true,
                            ) { onSelect(index) }
                        } else {
                            Modifier
                        },
                    ),
                verticalArrangement = Arrangement.spacedBy(5.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val fill by animateColorAsState(
                    if (index <= current) colors.primary else colors.surfaceContainerHigh,
                    tween(KairosMotion.VIEW_ENTER, easing = KairosMotion.easeOut),
                )
                Box(Modifier.size(circle).background(fill, CircleShape), contentAlignment = Alignment.Center) {
                    Crossfade(index < current, animationSpec = tween(KairosMotion.ICON_SWAP)) { checked ->
                        Box(Modifier.size(circle), contentAlignment = Alignment.Center) {
                            if (checked) {
                                Icon(painterResource(R.drawable.ic_check), contentDescription = null, Modifier.size(circle * 4 / 7), tint = colors.onPrimary)
                            } else {
                                Text(
                                    "${index + 1}",
                                    Modifier.clearAndSetSemantics {},
                                    color = if (index <= current) colors.onPrimary else colors.onSurface,
                                    style = KairosTheme.type.data.copy(fontWeight = FontWeight.SemiBold),
                                )
                            }
                        }
                    }
                }
                FittedText(
                    name,
                    KairosTheme.type.label.copy(textAlign = TextAlign.Center),
                    if (index == current) colors.onSurface else colors.onSurfaceVariant,
                    Modifier.clearAndSetSemantics {},
                )
            }
        }
    }
}

@Preview(widthDp = 380)
@Composable
private fun KairosStepsPreview() = KairosTheme {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) { repeat(3) { KairosSteps(listOf("Apuntes", "Qué sabes", "Cuándo"), it, {}) } }
}

@Preview(widthDp = 328, fontScale = 2f)
@Composable
private fun KairosStepsLargeFontPreview() = KairosTheme(light = true) { KairosSteps(listOf("Notizen", "Was du weißt", "Wann"), 1, {}) }
