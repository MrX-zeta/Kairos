package com.luis.kairos.core.designsystem

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Una pieza de lo que aún no llega, con la forma que le dé [modifier]. Solo donde se espera a la red.
 * Es muda: quien junta las piezas dice «Cargando» una sola vez.
 */
@Composable
fun KairosSkeleton(modifier: Modifier = Modifier) {
    // Termina entera: con «Quitar animaciones» se queda así, quieta.
    val pulse = rememberInfiniteTransition().animateFloat(
        0.45f,
        1f,
        infiniteRepeatable(tween(KairosMotion.SKELETON_PULSE, easing = LinearEasing), RepeatMode.Reverse),
    )
    Spacer(
        modifier
            .graphicsLayer { alpha = pulse.value }
            .background(KairosTheme.colors.surfaceContainerHigh, CircleShape),
    )
}

/** Si toca ver el esqueleto: sale tras una espera breve y, si sale, dura lo suficiente. Así nunca parpadea. */
@Composable
fun rememberSkeleton(loading: Boolean): Boolean {
    val waiting by rememberUpdatedState(loading)
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        val state = snapshotFlow { waiting }
        while (true) {
            state.first { it }
            if (withTimeoutOrNull(KairosMotion.SKELETON_DELAY) { state.first { !it } } == null) {
                shown = true
                delay(KairosMotion.SKELETON_VISIBLE)
                state.first { !it }
                shown = false
            }
        }
    }
    return shown
}

@Preview
@Composable
private fun KairosSkeletonPreview() = KairosTheme { KairosSkeleton(Modifier.size(200.dp, 14.dp)) }
