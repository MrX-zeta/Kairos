package com.luis.kairos.core.designsystem

import androidx.compose.foundation.LocalIndication
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalDensity
import com.luis.kairos.core.data.AppStyle
import com.luis.kairos.core.data.AppTheme

private val LocalStyle = staticCompositionLocalOf { AppStyle.KAIROS }

private val RoundShapes = KairosShapes()
private val SquareShapes = KairosShapes(square = true)

private val AppStyle.type: KairosType
    get() = when (this) {
        AppStyle.KAIROS, AppStyle.CESIUM -> InterType
        AppStyle.TERMINAL -> TerminalType
        AppStyle.LANTERN -> LanternType
    }
private val AppStyle.shapes: KairosShapes get() = if (this == AppStyle.TERMINAL) SquareShapes else RoundShapes

private fun KairosShapes.material() = Shapes(small = tab, medium = control, large = card, extraLarge = clock)

/** Sin color dinámico: cada tema trae sus dos modos. */
@Composable
fun KairosTheme(theme: AppTheme = AppTheme.EMBER, light: Boolean = false, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalStyle provides theme.style) {
        val style = theme.style
        MaterialTheme(
            theme.colorScheme(light),
            shapes = remember(style) { style.shapes.material() },
            typography = remember(style) { style.type.material() },
        ) {
            // Lo que no pide otra respuesta solo enseña el foco.
            CompositionLocalProvider(LocalIndication provides focusIndication(), content = content)
        }
    }
}

object KairosTheme {
    val style: AppStyle @Composable @ReadOnlyComposable get() = LocalStyle.current
    val colors: ColorScheme @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme
    val type: KairosType @Composable @ReadOnlyComposable get() = LocalStyle.current.type
    val shapes: KairosShapes @Composable @ReadOnlyComposable get() = LocalStyle.current.shapes
    val spacing = KairosSpacing
    val motion = KairosMotion

    /** Desde aquí las palabras largas ya no caben en media pantalla: lo que va lado a lado se apila. */
    val largeFont: Boolean @Composable @ReadOnlyComposable get() = LocalDensity.current.fontScale >= 1.3f
}
