package com.luis.kairos.core.designsystem

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private const val TICKS = 24
private const val LIT = 10

/**
 * Una carátula pequeña. Con [progress], de 0 a 1, enciende sus marcas en orden; nulo, da vueltas mientras se espera.
 * No dice nada por sí sola: el texto va al lado.
 */
@Composable
fun KairosLoader(modifier: Modifier = Modifier, progress: (() -> Float)? = null) {
    val turn = if (progress == null) {
        rememberInfiniteTransition().animateFloat(
            0f,
            TICKS.toFloat(),
            infiniteRepeatable(tween(KairosMotion.LOADER_TURN, easing = LinearEasing)),
        )
    } else {
        null
    }
    val lit = KairosTheme.colors.primary
    val off = KairosTheme.colors.surfaceContainerHigh
    Canvas(modifier.size(44.dp)) {
        val unit = size.minDimension / 44
        val head = turn?.value?.toInt() ?: 0
        repeat(TICKS) { tick ->
            val on = if (progress != null) tick < progress() * TICKS else (head - tick).mod(TICKS) < LIT
            val angle = tick * 2 * PI.toFloat() / TICKS
            val direction = Offset(sin(angle), -cos(angle)) * unit
            drawLine(if (on) lit else off, center + direction * 14.3f, center + direction * 19.8f, 2.64f * unit, StrokeCap.Round)
        }
    }
}

@Preview
@Composable
private fun KairosLoaderPreview() = KairosTheme { KairosLoader() }
