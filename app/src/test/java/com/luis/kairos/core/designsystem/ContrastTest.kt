package com.luis.kairos.core.designsystem

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.luis.kairos.core.data.AppStyle
import com.luis.kairos.core.data.AppTheme
import com.luis.kairos.core.data.SubjectColor
import org.junit.Assert.assertEquals
import org.junit.Test

class ContrastTest {

    private val schemes = AppTheme.entries.flatMap { theme ->
        listOf("$theme oscuro" to theme.colorScheme(light = false), "$theme claro" to theme.colorScheme(light = true))
    }

    private val ColorScheme.levels get() = listOf("fondo" to background, "superficie" to surface, "elevada" to surfaceContainerHigh)

    @Test
    fun `los textos de todos los esquemas cumplen 4,5 a 1`() = assertContrast(
        4.5f,
        schemes.flatMap { (theme, c) ->
            c.levels.flatMap { (name, background) ->
                listOf(
                    Pair("$theme texto en $name", c.onSurface to background),
                    Pair("$theme secundario en $name", c.onSurfaceVariant to background),
                    Pair("$theme concentración en $name", c.primaryText to background),
                    Pair("$theme descanso en $name", c.secondaryText to background),
                    Pair("$theme examen en $name", c.tertiaryText to background),
                )
            } + listOf(
                Pair("$theme sobre concentración", c.onPrimary to c.primary),
                Pair("$theme sobre descanso", c.onSecondary to c.secondary),
                Pair("$theme sobre examen", c.onTertiary to c.tertiary),
                Pair("$theme sobre el bloque de concentración", c.onPrimary to c.primaryBlock),
                Pair("$theme sobre el bloque de descanso", c.onPrimary to c.secondaryBlock),
                Pair("$theme sobre el bloque de examen", c.onTertiary to c.tertiaryBlock),
                Pair("$theme reloj de Cesio en pausa", c.onSurface to c.paused(c.primaryBlock)),
                Pair("$theme reloj de Cesio en pausa del descanso", c.onSurface to c.paused(c.secondaryBlock)),
                Pair("$theme botón Pausa", c.inverseOnSurface to c.onSurface),
                Pair("$theme eliminar", c.onError to c.error),
                Pair("$theme archivar", c.onError to c.archive),
            )
        },
    )

    @Test
    fun `el centro del reloj de Linterna cumple 4,5 a 1`() = assertContrast(
        4.5f,
        AppTheme.entries.filter { it.style == AppStyle.LANTERN }.flatMap { theme ->
            listOf(theme.colorScheme(light = false), theme.colorScheme(light = true)).flatMap { c ->
                listOf(c.primary to c.primaryText, c.secondary to c.secondaryText).flatMap { (accent, label) ->
                    listOf(label, c.onSurface, c.onSurfaceVariant).map { Pair("$theme, claro ${c.isLight}", it to c.lit(accent)) }
                }
            }
        },
    )

    @Test
    fun `los íconos y las marcas de todos los esquemas cumplen 3 a 1`() = assertContrast(
        3f,
        schemes.flatMap { (theme, c) ->
            // Sobre `elevada` van con su versión de texto, que ya se revisa arriba con 4,5 a 1.
            listOf("fondo" to c.background, "superficie" to c.surface).flatMap { (name, background) ->
                listOf(
                    Pair("$theme concentración en $name", c.primary to background),
                    Pair("$theme descanso en $name", c.secondary to background),
                    Pair("$theme examen en $name", c.tertiary to background),
                )
            }
        },
    )

    @Test
    fun `las ocho materias cumplen 4,5 a 1 en los dos modos`() = assertContrast(
        4.5f,
        SubjectColor.entries.flatMap { subject ->
            listOf(false, true).flatMap { light ->
                val c = AppTheme.EMBER.colorScheme(light)
                listOf(
                    Pair("$subject tinta, claro $light", subject.ink(light) to subject.container(light)),
                    Pair("$subject nombre, claro $light", c.onSubject to subject.container(light)),
                )
            }
        },
    )

    /** En «Próximas sesiones», en Estadísticas y en el color sugerido, la tinta va fuera de su fondo. */
    @Test
    fun `la tinta de las materias cumple 4,5 a 1 en todos los esquemas`() = assertContrast(
        4.5f,
        schemes.flatMap { (theme, c) ->
            SubjectColor.entries.flatMap { subject ->
                listOf("fondo" to c.background, "superficie" to c.surface).map { (name, background) ->
                    Pair("$theme $subject en $name", subject.ink(c.isLight) to background)
                }
            }
        },
    )

    private fun assertContrast(minimum: Float, pairs: List<Pair<String, Pair<Color, Color>>>) {
        val failing = pairs.filter { (_, colors) -> contrast(colors.first, colors.second) < minimum }
            .map { (name, colors) -> "$name: ${contrast(colors.first, colors.second)}" }
        assertEquals(emptyList<String>(), failing)
    }

    private fun contrast(a: Color, b: Color): Float {
        val (dark, light) = listOf(a.luminance(), b.luminance()).sorted()
        return (light + 0.05f) / (dark + 0.05f)
    }
}
