package com.luis.kairos.feature.settings

import android.content.res.Configuration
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
import com.luis.kairos.core.data.textLocale
import com.luis.kairos.core.data.withLocale
import com.luis.kairos.core.designsystem.KairosTheme
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import org.junit.Assert.assertEquals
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
            AppLanguage.SPANISH to listOf("En 1 día", "En 6 días", "martes 29 dic"),
            AppLanguage.ENGLISH to listOf("In 1 day", "In 6 days", "Tuesday, Dec 29"),
            AppLanguage.FRENCH to listOf("Dans 1 jour", "Dans 6 jours", "mardi 29 déc."),
            AppLanguage.GERMAN to listOf("In 1 Tag", "In 6 Tagen", "Dienstag, 29. Dez."),
            AppLanguage.CHINESE to listOf("1 天后", "6 天后", "12月29日星期二"),
        )
        AppLanguage.entries.forEach { language ->
            val resources = context.withLocale(Locale.forLanguageTag(language.tag)).resources
            assertEquals(language, resources.language)
            val date = DateTimeFormatter.ofPattern(resources.getString(R.string.date_pattern_short), resources.textLocale).format(exam)
            val days = listOf(1, 6).map { resources.getQuantityString(R.plurals.home_exam_in_days, it, it) }
            assertEquals(expected[language], days + date)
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
    fun soloAvisaSiSeEligeOtroIdioma() {
        val chosen = mutableListOf<AppLanguage>()
        rule.setContent { KairosTheme { LanguageScreen(AppLanguage.SPANISH, { chosen += it }, {}) } }
        rule.onNode(isSelectable() and hasText("Español")).assertIsSelected().performClick()
        rule.onNode(isSelectable() and hasText("Deutsch")).performClick()
        assertEquals(listOf(AppLanguage.GERMAN), chosen)
    }
}
