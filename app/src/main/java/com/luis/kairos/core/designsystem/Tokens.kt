package com.luis.kairos.core.designsystem

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector2D
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import kotlinx.coroutines.launch

/** Con [square], todo lleva esquinas rectas, también lo que sería un círculo. */
class KairosShapes internal constructor(private val square: Boolean = false) {
    val clock = corner(30.dp)
    val dialog = corner(28.dp)
    val heatMap = corner(26.dp)
    val heatDay = corner(9.dp)
    val heatLegend = corner(4.dp)
    val card = corner(22.dp)

    /** Botones de diálogo y contenedor de pestañas. */
    val group = corner(18.dp)
    val control = corner(16.dp)
    val tab = corner(14.dp)
    val circle: CornerBasedShape = if (square) corner(0.dp) else CircleShape

    private fun corner(size: Dp) = RoundedCornerShape(if (square) 0.dp else size)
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
    const val VIEW_ENTER = 200
    const val VIEW_EXIT = 90
    const val PHASE_CHANGE = 400
    const val HEAT_ENTER = 450
    const val MARK_FADE = 200
    const val ICON_SWAP = 180
    const val SNACKBAR_ENTER = 250
    const val SNACKBAR_VISIBLE = 4_000L
    const val STAGGER = 40
    const val PRESS = 120
    const val LOADER_TURN = 1_200
    const val SKELETON_DELAY = 150L
    const val SKELETON_VISIBLE = 300L
    const val SKELETON_PULSE = 1_000
    const val PRESSED_SCALE = 0.97f

    /** En Terminal: lo que tarda una pieza en llegar a su sombra. */
    const val SINK = 90

    /** En Terminal: cada letra del título de una pantalla, el máximo de todas y cada parpadeo del cursor. */
    const val TITLE_LETTER = 45
    const val TITLE_MAX = 420
    const val CURSOR_BLINK = 450

    /** Los relojes de Terminal y Linterna. */
    const val CLOCK_ENTER = 900
    const val CLOCK_CHANGE = 1_100
    const val CLOCK_PAUSE = 220

    /** Arranca rápido y frena: la respuesta se nota desde el primer cuadro. */
    val easeOut = CubicBezierEasing(0.23f, 1f, 0.32f, 1f)

    val screenEnter = fadeIn(tween(SCREEN_ENTER, easing = easeOut))
    val screenExit = fadeOut(tween(SCREEN_EXIT, easing = easeOut))

    /** Una fila o una celda que aparece o se borra. */
    val itemEnter = tween<Float>(SCREEN_ENTER, easing = easeOut)
    val itemExit = tween<Float>(SCREEN_EXIT, easing = easeOut)

    /** De un lugar a otro, sin rebote. Si cambia el destino, sigue desde donde va y con la misma velocidad. */
    fun <T> travel(threshold: T? = null) = spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMediumLow, threshold)

    /** Entre vistas del mismo nivel: la nueva entra [shift] píxeles desde el lado hacia el que se avanza y la de antes sale más rápido. [size] mueve el alto. */
    fun sideways(forward: Boolean, shift: Int, size: FiniteAnimationSpec<IntSize> = snap()): ContentTransform {
        val side = if (forward) shift else -shift
        return ContentTransform(
            fadeIn(tween(VIEW_ENTER, easing = easeOut)) + slideInHorizontally(tween(VIEW_ENTER, easing = easeOut)) { side },
            fadeOut(tween(VIEW_EXIT, easing = easeOut)) + slideOutHorizontally(tween(VIEW_EXIT, easing = easeOut)) { -side },
            sizeTransform = SizeTransform(clip = false) { _, _ -> size },
        )
    }

    /** Lo nuevo aparece encima y lo de antes espera debajo: lo que coincide no se mueve ni se aclara. Pide un fondo opaco. */
    val dissolve = fadeIn(tween(SCREEN_ENTER, easing = easeOut)) togetherWith fadeOut(snap(SCREEN_ENTER))
}

/** Lo que se mueve una vista al entrar o salir hacia un lado. */
internal val ViewShift = 24.dp

/** Al cambiar de lugar dentro de su contenedor, va con resorte desde donde está. */
@Composable
internal fun Modifier.placementMotion(): Modifier {
    val scope = rememberCoroutineScope()
    var target by remember { mutableStateOf(IntOffset.Zero) }
    var place by remember { mutableStateOf<Animatable<IntOffset, AnimationVector2D>?>(null) }
    return onPlaced { target = it.positionInParent().round() }.offset {
        val current = place ?: Animatable(target, IntOffset.VectorConverter).also { place = it }
        if (current.targetValue != target) {
            scope.launch { current.animateTo(target, KairosMotion.travel()) }
        }
        current.value - target
    }
}

/** Al borrar o archivar, la fila sale y las demás suben con resorte. Sin [moves] se acomodan al instante. */
fun Modifier.rowMotion(scope: LazyItemScope, moves: Boolean = true): Modifier = with(scope) {
    animateItem(
        fadeInSpec = KairosMotion.itemEnter,
        placementSpec = if (moves) KairosMotion.travel(IntOffset(1, 1)) else null,
        fadeOutSpec = KairosMotion.itemExit,
    )
}
