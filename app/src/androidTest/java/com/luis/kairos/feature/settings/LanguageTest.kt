package com.luis.kairos.feature.settings

import android.app.LocaleManager
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.performClick
import androidx.test.platform.app.InstrumentationRegistry
import com.luis.kairos.R
import com.luis.kairos.core.data.AppLanguage
import com.luis.kairos.core.data.language
import com.luis.kairos.core.data.localeFrom
import com.luis.kairos.core.data.shortDate
import com.luis.kairos.core.data.textLocale
import com.luis.kairos.core.data.withLocale
import com.luis.kairos.core.data.withSavedLanguage
import com.luis.kairos.core.designsystem.KairosTheme
import java.time.LocalDate
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test

class LanguageTest {
    @get:Rule
    val rule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun cadaIdiomaTieneSusTextosPluralesYFechas() {
        val exam = LocalDate.of(2026, 12, 29)
        val expected = mapOf(
            AppLanguage.SPANISH to listOf("En 1 día", "En 6 días", "Martes 29 dic", "Martes 5 ene 2027"),
            AppLanguage.ENGLISH to listOf("In 1 day", "In 6 days", "Tuesday, Dec 29", "Tuesday, Jan 5, 2027"),
            AppLanguage.FRENCH to listOf("Dans 1 jour", "Dans 6 jours", "Mardi 29 déc.", "Mardi 5 janv. 2027"),
            AppLanguage.GERMAN to listOf("In 1 Tag", "In 6 Tagen", "Dienstag, 29. Dez.", "Dienstag, 5. Jan. 2027"),
            AppLanguage.CHINESE to listOf("1 天后", "6 天后", "12月29日星期二", "2027年1月5日星期二"),
        )
        AppLanguage.entries.forEach { language ->
            val resources = context.withLocale(Locale.forLanguageTag(language.tag)).resources
            assertEquals(language, resources.language)
            val dates = listOf(exam, exam.plusDays(7)).map { resources.shortDate(it, today = exam) }
            val days = listOf(1, 6).map { resources.getQuantityString(R.plurals.home_exam_in_days, it, it) }
            assertEquals(expected[language], days + dates)
        }
    }

    @Test
    fun lasFechasSiguenElIdiomaDeLosTextosYLaRegionDelTelefono() {
        fun phone(tags: String) = Configuration().apply { setLocales(LocaleList.forLanguageTags(tags)) }
            .let { context.createConfigurationContext(it).resources }
        assertEquals("es", phone("it").textLocale.toLanguageTag())
        assertEquals("es-MX", phone("es-MX").textLocale.toLanguageTag())
        // El segundo idioma del teléfono sí está traducido.
        assertEquals("de-AT", phone("it,de-AT").textLocale.toLanguageTag())
    }

    @Test
    fun elegirUnIdiomaConservaLaRegionSiElTelefonoLoTiene() {
        val phone = LocaleList.forLanguageTags("zh-Hant-TW,es-MX")
        assertEquals("es-MX", AppLanguage.SPANISH.localeFrom(phone).toLanguageTag())
        assertEquals("de", AppLanguage.GERMAN.localeFrom(phone).toLanguageTag())
        assertEquals("zh", AppLanguage.CHINESE.localeFrom(phone).toLanguageTag())
    }

    @Test
    fun sinPantallaAbiertaLosTextosSiguenEnElIdiomaDeLaApp() {
        assumeTrue(Build.VERSION.SDK_INT >= 33)
        val manager = context.getSystemService(LocaleManager::class.java)
        val before = manager.applicationLocales
        try {
            manager.applicationLocales = LocaleList.forLanguageTags("de")
            // Así queda el proceso cuando cambia algo del teléfono y no hay ninguna pantalla.
            val process = context.withLocale(Locale.ENGLISH)
            assertEquals(AppLanguage.GERMAN, process.withSavedLanguage().resources.language)
        } finally {
            manager.applicationLocales = before
        }
    }

    @Test
    fun soloAvisaSiSeEligeOtroIdioma() {
        val chosen = mutableListOf<AppLanguage>()
        rule.setContent { KairosTheme { LanguageScreen(AppLanguage.SPANISH, { chosen += it }, {}) } }
        rule.onNode(isSelectable() and hasText("Español")).assertIsSelected().performClick()
        rule.onNode(isSelectable() and hasText("Deutsch")).performClick()
        assertEquals(listOf(AppLanguage.GERMAN), chosen)
    }
}
