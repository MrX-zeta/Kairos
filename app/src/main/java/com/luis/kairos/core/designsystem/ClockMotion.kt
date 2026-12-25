package com.luis.kairos.core.designsystem

import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorProducer
import androidx.compose.ui.graphics.lerp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.luis.kairos.core.data.Phase

/** Lo que tarda en llegar el estado al volver a la app. Lo que cambie en ese rato pasó mientras no se veía. */
private const val RETURN_MS = 500L

/** Un cambio que lleva más que esto no acaba de pasar. */
private const val JUST_NOW_MS = 1_500L

/** La entrada, el fin de fase y la pausa de los relojes que se dibujan solos. */
internal class ClockMotion(phase: Phase, internal var idle: Boolean, val pause: State<Float>) {
    /** La fase que se dibuja: espera a que termine un cambio antes de empezar otro. */
    var phase by mutableStateOf(phase)
        internal set

    /** De 0 a 1 al empezar una sesión. */
    val entry = Animatable(1f)

    /** De 0 a 1 al cambiar de fase. */
    val change = Animatable(1f)

    val changing get() = change.value < 1f

    /** El color de la fase, desde el de la anterior, y apagado en pausa. */
    fun ink(focus: Color, rest: Color, paused: Color) = ColorProducer {
        val left = 1 - change.value
        val (now, before) = if (phase == Phase.FOCUS) focus to rest else rest to focus
        lerp(lerp(before, now, 1 - left * left * left), paused, pause.value)
    }
}

/** Al volver a la app nada se repite: se dibuja como va. */
@Composable
internal fun rememberClockMotion(phase: Phase, idle: Boolean, paused: Boolean, remainingMs: () -> Long, totalMs: Long): ClockMotion {
    val pause = animateFloatAsState(if (paused) 1f else 0f, tween(KairosMotion.CLOCK_PAUSE, easing = KairosMotion.easeOut))
    val motion = remember { ClockMotion(phase, idle, pause) }
    val returned = remember { longArrayOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_START) { returned[0] = SystemClock.uptimeMillis() }
    val current by rememberUpdatedState(phase to idle)
    val elapsed by rememberUpdatedState({ totalMs - remainingMs() })
    LaunchedEffect(Unit) {
        // Mientras corre un movimiento, lo que cambie espera su turno.
        snapshotFlow { current }.collect { (next, idle) ->
            val seen = SystemClock.uptimeMillis() - returned[0] > RETURN_MS && elapsed() < JUST_NOW_MS
            val starts = motion.idle && !idle
            motion.idle = idle
            when {
                next != motion.phase -> {
                    if (seen) motion.change.snapTo(0f)
                    motion.phase = next
                    motion.change.animateTo(1f, tween(KairosMotion.CLOCK_CHANGE, easing = LinearEasing))
                }
                starts && seen -> {
                    motion.entry.snapTo(0f)
                    motion.entry.animateTo(1f, tween(KairosMotion.CLOCK_ENTER, easing = LinearEasing))
                }
            }
        }
    }
    return motion
}
