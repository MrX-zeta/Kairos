package com.luis.kairos.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.ui.unit.IntOffset
import androidx.navigation.NavBackStackEntry
import com.luis.kairos.core.designsystem.KairosMotion

private typealias Screens = AnimatedContentTransitionScope<NavBackStackEntry>

/** De qué lado viene una pantalla que se abre encima de otra. */
internal enum class Origin(val enter: SlideDirection, val exit: SlideDirection) {
    /** Detalle: entra desde el final. */
    END(SlideDirection.Start, SlideDirection.End),

    /** Formularios y Buscar: suben desde abajo. */
    BELOW(SlideDirection.Up, SlideDirection.Down),
}

/** Nulo en los cuatro destinos. */
internal fun originOf(route: String?): Origin? = when {
    TopDestination.entries.any { it.route == route } -> null
    route in Details -> Origin.END
    else -> Origin.BELOW
}

private val NavBackStackEntry.origin get() = originOf(destination.route)
private val NavBackStackEntry.order get() = TopDestination.entries.indexOfFirst { it.route == destination.route }

private val Enter = tween<IntOffset>(KairosMotion.SCREEN_ENTER, easing = KairosMotion.easeOut)
private val Exit = tween<IntOffset>(KairosMotion.SCREEN_EXIT, easing = KairosMotion.easeOut)

/** Con el gesto de volver, la pantalla avanza a la par del dedo. */
private val Follow = tween<IntOffset>(KairosMotion.SCREEN_EXIT, easing = LinearEasing)

private fun Screens.between(shift: Int) =
    if (initialState.origin == null && targetState.origin == null) {
        KairosMotion.sideways(targetState.order > initialState.order, shift)
    } else {
        null
    }

internal fun Screens.opening(shift: Int): EnterTransition =
    between(shift)?.targetContentEnter
        ?: targetState.origin?.let { slideIntoContainer(it.enter, Enter) }
        ?: KairosMotion.screenEnter

/** La de abajo se queda quieta mientras la cubren. */
internal fun Screens.covered(shift: Int): ExitTransition =
    between(shift)?.initialContentExit
        ?: if (targetState.origin == null) KairosMotion.screenExit else ExitTransition.KeepUntilTransitionsFinished

internal fun Screens.uncovered(shift: Int): EnterTransition = between(shift)?.targetContentEnter ?: EnterTransition.None

/** Se va por donde vino. Con [followsFinger], sin curva. */
internal fun Screens.closing(shift: Int, followsFinger: Boolean = false): ExitTransition {
    val spec: FiniteAnimationSpec<IntOffset> = if (followsFinger) Follow else Exit
    return between(shift)?.initialContentExit
        ?: initialState.origin?.let { slideOutOfContainer(it.exit, spec) }
        ?: KairosMotion.screenExit
}
