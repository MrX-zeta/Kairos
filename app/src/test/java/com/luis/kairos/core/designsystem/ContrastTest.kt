package com.luis.kairos.core.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.luis.kairos.core.data.AppTheme
import com.luis.kairos.core.data.SubjectColor
import org.junit.Assert.assertEquals
import org.junit.Test

class ContrastTest {

    @Test
    fun `los textos de los seis temas cumplen 4,5 a 1`() = assertReadable(
        AppTheme.entries.flatMap { theme ->
            val c = theme.colorScheme
            val onDark = listOf("fondo" to c.background, "superficie" to c.surface, "elevada" to c.surfaceContainerHigh)
                .flatMap { (name, background) ->
                    listOf(
                        Pair("$theme texto en $name", c.onSurface to background),
                        Pair("$theme secundario en $name", c.onSurfaceVariant to background),
                        Pair("$theme concentración en $name", c.primary to background),
                        Pair("$theme descanso en $name", c.secondary to background),
                        Pair("$theme examen en $name", c.tertiary to background),
                    )
                }
            onDark + listOf(
                Pair("$theme sobre concentración", c.onPrimary to c.primary),
                Pair("$theme sobre descanso", c.onSecondary to c.secondary),
                Pair("$theme sobre examen", c.onTertiary to c.tertiary),
                Pair("$theme botón Pausa", c.onPrimary to c.onSurface),
                Pair("$theme eliminar", c.onError to c.error),
                Pair("$theme archivar", c.onError to c.archive),
            )
        },
    )

    @Test
    fun `las ocho materias cumplen 4,5 a 1`() = assertReadable(
        SubjectColor.entries.flatMap {
            listOf(
                Pair("$it tinta", it.ink to it.container),
                Pair("$it nombre", AppTheme.EMBER.colorScheme.onSubject to it.container),
            )
        },
    )

    private fun assertReadable(pairs: List<Pair<String, Pair<Color, Color>>>) {
        val failing = pairs.filter { (_, colors) -> contrast(colors.first, colors.second) < 4.5f }
            .map { (name, colors) -> "$name: ${contrast(colors.first, colors.second)}" }
        assertEquals(emptyList<String>(), failing)
    }

    private fun contrast(a: Color, b: Color): Float {
        val (dark, light) = listOf(a.luminance(), b.luminance()).sorted()
        return (light + 0.05f) / (dark + 0.05f)
    }
}
