package com.luis.kairos.core.designsystem

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp

object KairosShapes {
    val clock = RoundedCornerShape(30.dp)
    val dialog = RoundedCornerShape(28.dp)
    val heatMap = RoundedCornerShape(26.dp)
    val heatDay = RoundedCornerShape(9.dp)
    val heatLegend = RoundedCornerShape(4.dp)
    val card = RoundedCornerShape(22.dp)

    /** Botones de diálogo y contenedor de pestañas. */
    val group = RoundedCornerShape(18.dp)
    val control = RoundedCornerShape(16.dp)
    val tab = RoundedCornerShape(14.dp)
}

object KairosSpacing {
    val betweenCards = 8.dp
    val screenMargin = 16.dp
    val betweenSections = 24.dp
    val minTouch = 48.dp
}

/**
 * Duraciones en milisegundos. Con «Quitar animaciones», Android pone su escala en 0 y Compose
 * termina cada animación al instante, así que no hace falta otra variante.
 */
object KairosMotion {
    const val SCREEN_ENTER = 250
    const val SCREEN_EXIT = 180
    const val PHASE_CHANGE = 400
    const val MARK_FADE = 200
    const val ICON_SWAP = 180
    const val SNACKBAR_ENTER = 250
    const val SNACKBAR_VISIBLE = 4_000L
    const val STAGGER = 40
    const val PRESS = 120
    const val PRESSED_SCALE = 0.97f

    /** Arranca rápido y frena: la respuesta se nota desde el primer cuadro. */
    val easeOut = CubicBezierEasing(0.23f, 1f, 0.32f, 1f)

    val screenEnter = fadeIn(tween(SCREEN_ENTER, easing = easeOut))
    val screenExit = fadeOut(tween(SCREEN_EXIT, easing = easeOut))
}

/** Al borrar o archivar, la fila sale y las demás suben con resorte. Sin [moves] se acomodan al instante. */
fun Modifier.rowMotion(scope: LazyItemScope, moves: Boolean = true): Modifier = with(scope) {
    animateItem(
        fadeInSpec = tween(KairosMotion.SCREEN_ENTER, easing = KairosMotion.easeOut),
        placementSpec = if (moves) spring(Spring.DampingRatioLowBouncy, Spring.StiffnessMediumLow, IntOffset(1, 1)) else null,
        fadeOutSpec = tween(KairosMotion.SCREEN_EXIT, easing = KairosMotion.easeOut),
    )
}
