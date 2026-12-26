package com.luis.kairos.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.Locales
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.then
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.dp
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.Espresso.pressBack
import androidx.test.espresso.action.ViewActions
import androidx.test.espresso.matcher.RootMatchers.isDialog
import androidx.test.espresso.matcher.ViewMatchers.isRoot
import androidx.test.platform.app.InstrumentationRegistry
import com.luis.kairos.R
import com.luis.kairos.core.data.AppStyle
import com.luis.kairos.core.data.AppTheme
import com.luis.kairos.core.data.Phase
import kotlin.math.hypot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class ComponentsTest {
    @get:Rule
    val rule = createComposeRule()

    private val events = mutableListOf<String>()

    private fun text(id: Int) = InstrumentationRegistry.getInstrumentation().targetContext.getString(id)

    private fun showRow() = rule.setContent {
        KairosTheme {
            KairosSwipeRow(
                KairosTheme.colors.surface,
                onClick = { events += "abrir" },
                onArchive = { events += "archivar" },
                onDelete = { events += "eliminar" },
            ) { Text("Redes") }
        }
    }

    @Test
    fun deslizarDescubreLasAccionesYTocarUnaCierraLaFila() {
        showRow()
        rule.onNodeWithText(text(R.string.swipe_delete)).assertDoesNotExist()

        rule.onNodeWithText("Redes").performTouchInput { swipeLeft() }
        rule.onNodeWithText(text(R.string.swipe_delete)).performClick()

        assertEquals(listOf("eliminar"), events)
        rule.onNodeWithText(text(R.string.swipe_delete)).assertDoesNotExist()
    }

    @Test
    fun tocarUnaFilaAbiertaSoloLaCierra() {
        showRow()
        rule.onNodeWithText("Redes").performTouchInput { swipeLeft() }
        rule.onNodeWithText("Redes").performClick()
        assertEquals(emptyList<String>(), events)

        rule.onNodeWithText("Redes").performClick()
        assertEquals(listOf("abrir"), events)
    }

    @Test
    fun talkBackTieneLasMismasAccionesQueDeslizar() {
        showRow()
        val actions = rule.onNodeWithText("Redes").fetchSemanticsNode().config[SemanticsActions.CustomActions]

        assertEquals(listOf(text(R.string.swipe_archive), text(R.string.swipe_delete)), actions.map { it.label })
        rule.runOnIdle { actions.forEach { it.action() } }
        assertEquals(listOf("archivar", "eliminar"), events)
    }

    private fun showFab() = rule.setContent {
        KairosTheme {
            KairosFab({ events += "sesión" }, { events += "examen" }, { events += "materia" }, Modifier.testTag("fab"))
        }
    }

    @Test
    fun elegirUnaAccionDelFabLoCierra() {
        showFab()
        rule.onNodeWithContentDescription(text(R.string.fab_open)).performClick()
        rule.onNodeWithText(text(R.string.fab_exam)).performClick()

        assertEquals(listOf("examen"), events)
        rule.onNodeWithText(text(R.string.fab_exam)).assertDoesNotExist()
    }

    @Test
    fun elFabSeCierraConAtrasYAlTocarFuera() {
        showFab()
        val subject = rule.onNodeWithText(text(R.string.fab_subject))

        rule.onNodeWithContentDescription(text(R.string.fab_open)).performClick()
        subject.assertIsDisplayed()
        pressBack()
        subject.assertDoesNotExist()

        rule.onNodeWithContentDescription(text(R.string.fab_open)).performClick()
        rule.onNodeWithTag("fab").performTouchInput { down(topLeft); up() }
        subject.assertDoesNotExist()
        assertEquals(emptyList<String>(), events)
    }

    @Test
    fun elDialogoConfirmaCancelaYSeCierraConAtras() {
        var visible by mutableStateOf(true)
        rule.setContent {
            KairosTheme {
                Box(Modifier.fillMaxSize()) {
                    if (visible) {
                        KairosDialog("Título", "Texto", "Eliminar", { events += "confirmar" }, { events += "cerrar"; visible = false })
                    }
                }
            }
        }
        rule.onNodeWithText("Eliminar").performClick()
        assertEquals(listOf("confirmar"), events)

        rule.onNodeWithText(text(R.string.dialog_cancel)).performClick()
        rule.onNodeWithText("Título").assertDoesNotExist()

        rule.runOnIdle { visible = true }
        rule.onNodeWithText("Título").assertIsDisplayed()
        // En la ventana del diálogo: si todavía no tiene el foco, Espresso elegiría la de abajo.
        onView(isRoot()).inRoot(isDialog()).perform(ViewActions.pressBack())
        rule.onNodeWithText("Título").assertDoesNotExist()
        assertEquals(listOf("confirmar", "cerrar", "cerrar"), events)
    }

    @Test
    fun elTextoSeEncogeAntesQueCortarseConLetraAl200() {
        rule.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.FontScale(2f)) {
                // Una semana del mapa de calor, en alemán.
                KairosTheme { Box(Modifier.width(57.dp)) { FittedText("30. Nov.", KairosTheme.type.label, KairosTheme.colors.onSurface) } }
            }
        }
        val layouts = mutableListOf<TextLayoutResult>()
        rule.onNodeWithText("30. Nov.").performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        assertFalse(layouts.single().hasVisualOverflow)
    }

    @Test
    fun unaPalabraQueNoCabeSeParteEntreSilabas() {
        val word = "Konzentrationssitzung"
        // Las sílabas salen del idioma del texto; sin esto, del que tenga el teléfono.
        val german = LocaleList("de")
        rule.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.Locales(german) then DeviceConfigurationOverride.FontScale(1f)) {
                KairosTheme { Box(Modifier.width(130.dp)) { Text(word, style = KairosTheme.type.body.copy(localeList = german)) } }
            }
        }
        val layouts = mutableListOf<TextLayoutResult>()
        rule.onNodeWithText(word).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        assertEquals("Konzentrations", word.take(layouts.single().getLineEnd(0)))
    }

    @Test
    fun losTextosDelRelojNoPisanLasMarcasConLetraAl200() {
        rule.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.FontScale(2f)) {
                // Lo que queda a los lados en una pantalla de 360 dp. En cero, todas las marcas están apagadas.
                KairosTheme { KairosClock(Phase.FOCUS, false, { 0 }, 1_500_000, 1, "Fokus", "Sitzung 1 von 4", "", Modifier.width(328.dp)) }
            }
        }
        val pixels = rule.onNodeWithContentDescription("Sitzung 1 von 4", substring = true).captureToImage().toPixelMap()
        val center = pixels.width / 2f
        val ring = 142 * pixels.width / FACE
        // Solo la mitad de abajo: en cero, la manecilla está arriba.
        val touching = (pixels.height / 2 until pixels.height).sumOf { y ->
            (0 until pixels.width).count { x -> hypot(x - center, y - center) > ring && pixels[x, y].luminance() > 0.15f }
        }
        assertEquals(0, touching)
    }

    @Test
    fun elAvisoConBotonNoAplastaElTextoConLetraAl200() {
        rule.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.FontScale(2f)) {
                KairosTheme { Box(Modifier.width(320.dp)) { KairosSnackbar("Examen agregado", {}, action = "Deshacer") } }
            }
        }
        val message = rule.onNodeWithText("Examen agregado").getUnclippedBoundsInRoot()
        val action = rule.onNodeWithText("Deshacer").assertIsDisplayed().getUnclippedBoundsInRoot()
        assertTrue(action.top >= message.bottom)
    }

    /** El dibujo es decorativo: TalkBack lee lo mismo en todos los estilos, y terminar es un botón. */
    @Test
    fun elRelojSeLeeIgualEnTodosLosEstilos() {
        var theme by mutableStateOf(AppTheme.EMBER)
        rule.setContent {
            KairosTheme(theme) {
                SessionClock(
                    Phase.FOCUS, false, true, { 1_104_000 }, 1_500_000, 2, 4, "数据库", "En pausa", "2 de 4", "Sesión 2 de 4",
                    "Después, descanso de 5 minutos", Modifier.width(328.dp), onEnd = { events += "terminar" },
                )
            }
        }
        fun read() = rule.onNode(hasContentDescription("Sesión 2 de 4", substring = true)).fetchSemanticsNode()
            .config[SemanticsProperties.ContentDescription].single()
        val kairos = read()
        AppStyle.entries.forEach { style ->
            theme = AppTheme.entries.first { it.style == style }
            rule.waitForIdle()
            assertEquals("$style", kairos, read())
            rule.onNodeWithText(text(R.string.timer_end), ignoreCase = true).performClick()
        }
        assertEquals(AppStyle.entries.map { "terminar" }, events)
    }

    @Test
    fun enTerminalSeVeEnMinusculasPeroSeLeeComoSeEscribio() {
        val shown = mutableListOf<String>()
        var arrival by mutableIntStateOf(0)
        rule.mainClock.autoAdvance = false
        rule.setContent {
            KairosTheme(AppTheme.AMBER) {
                CompositionLocalProvider(LocalArrival provides arrival) {
                    KairosTitle("Estadísticas", KairosTheme.type.screenTitle, Modifier.background(KairosTheme.colors.background), prompt = true)
                }
                Text("Redes", onTextLayout = { shown += it.layoutInput.text.text })
                Text("Redes el 29. Dezember. Únete a Redes", names = listOf("Redes"), onTextLayout = { shown += it.layoutInput.text.text })
                Text("Bd", asWritten = true, onTextLayout = { shown += it.layoutInput.text.text })
            }
        }
        // Desde el primer cuadro, aunque todavía se esté escribiendo.
        rule.onNodeWithText("Estadísticas").assertIsDisplayed()
        rule.onNodeWithText("Redes").assertIsDisplayed()
        assertEquals(listOf("redes", "Redes el 29. Dezember. únete a Redes", "Bd"), shown.distinct())

        // Se escribe al entrar, y al volver a entrar; su lugar no cambia.
        fun ink() = rule.onNodeWithText("Estadísticas").captureToImage().toPixelMap().let { map ->
            (0 until map.width).count { x -> (0 until map.height).any { y -> map[x, y].luminance() > 0.5f } }
        }
        val size = rule.onNodeWithText("Estadísticas").fetchSemanticsNode().size
        rule.mainClock.advanceTimeBy(100)
        val typing = ink()
        rule.mainClock.advanceTimeBy(3_000)
        val typed = ink()
        assertTrue("$typing de $typed", typing < typed / 2)
        rule.runOnUiThread { arrival = 1 }
        rule.mainClock.advanceTimeBy(150)
        assertTrue(ink() < typed / 2)
        assertEquals(size, rule.onNodeWithText("Estadísticas").fetchSemanticsNode().size)
    }

    @Test
    fun elEsqueletoEsperaUnPocoYNoParpadea() {
        var loading by mutableStateOf(true)
        var shown = false
        rule.mainClock.autoAdvance = false
        rule.setContent { shown = rememberSkeleton(loading) }
        fun after(ms: Long): Boolean {
            rule.mainClock.advanceTimeBy(ms)
            return shown
        }
        // Una respuesta rápida no lo enseña.
        assertFalse(after(100))
        loading = false
        assertFalse(after(400))
        // Una lenta sí, y no se va antes de 300 ms aunque ya haya llegado.
        loading = true
        assertFalse(after(100))
        assertTrue(after(100))
        loading = false
        assertTrue(after(150))
        assertFalse(after(250))
    }

    @Test
    fun unToqueBreveTerminaDeBajarYArrastrarNo() {
        val interaction = MutableInteractionSource()
        lateinit var press: State<Float>
        rule.mainClock.autoAdvance = false
        rule.setContent { press = rememberPress(interaction) }
        fun after(ms: Long): Float {
            rule.mainClock.advanceTimeBy(ms)
            return press.value
        }
        after(50)
        val tap = PressInteraction.Press(Offset.Zero)
        interaction.tryEmit(tap)
        after(20)
        interaction.tryEmit(PressInteraction.Release(tap))
        assertTrue((1..8).maxOf { after(16) } > 0.95f)
        assertEquals(0f, after(300))

        val drag = PressInteraction.Press(Offset.Zero)
        interaction.tryEmit(drag)
        val before = after(20)
        interaction.tryEmit(PressInteraction.Cancel(drag))
        assertTrue((1..8).maxOf { after(16) } <= before + 0.2f)
        assertEquals(0f, after(300))
    }

    @Test
    fun elIndicadorApareceEnSuLugarYSeRedirigeDesdeDondeVa() {
        var selected by mutableIntStateOf(2)
        lateinit var position: State<Float>
        rule.mainClock.autoAdvance = false
        rule.setContent { position = rememberIndicator(selected) }
        rule.mainClock.advanceTimeBy(100)
        assertEquals(2f, position.value)

        rule.runOnUiThread { selected = 0 }
        rule.mainClock.advanceTimeBy(120)
        val halfway = position.value
        assertTrue(halfway in 0.1f..1.9f)
        rule.runOnUiThread { selected = 1 }
        rule.mainClock.advanceTimeBy(32)
        assertEquals(halfway, position.value, 0.4f)
        rule.mainClock.advanceTimeBy(1_000)
        assertEquals(1f, position.value)
    }

    @Test
    fun elNumeroDeSesionesNoSeEncogeConLetraAl200() {
        lateinit var spoken: String
        rule.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.FontScale(2f)) {
                KairosTheme { KairosSessionCount("Sesiones", "Unas 2 horas y media", 6, {}) }
            }
            spoken = pluralStringResource(R.plurals.session_count, 6, 6)
        }
        // Se mide el dibujo: la casilla no cambia de tamaño cuando el número se encoge.
        val pixels = rule.onNodeWithContentDescription(spoken).captureToImage().toPixelMap()
        val inked = (0 until pixels.height).count { y -> (0 until pixels.width).any { x -> pixels[x, y].luminance() > 0.6f } }
        assertTrue("$inked px", inked > with(rule.density) { 20.dp.toPx() })
    }
}
