package com.luis.kairos.core.data

import android.app.Activity
import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build
import android.os.LocaleList
import androidx.core.content.edit
import com.luis.kairos.KairosApp
import com.luis.kairos.R
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Los idiomas traducidos. [tag] es el de su carpeta de recursos. */
enum class AppLanguage(val tag: String) { SPANISH("es"), ENGLISH("en"), FRENCH("fr"), GERMAN("de"), CHINESE("zh") }

private const val FILE = "kairos_language"
private const val TAG = "tag"

/** El idioma en que están los textos: si el del teléfono no está traducido, Android muestra el español. */
val Resources.language: AppLanguage
    get() = getString(R.string.language_tag).let { tag -> AppLanguage.entries.first { it.tag == tag } }

/** El mismo idioma con la región del teléfono, para fechas y horas. */
val Resources.textLocale: Locale get() = language.localeFrom(configuration.locales)

/** «Martes 29 dic». Lleva el año si no es el de [today]. */
fun Resources.shortDate(date: LocalDate, today: LocalDate = LocalDate.now(DeviceClock)): String =
    shortDateInside(date, today).replaceFirstChar { it.titlecase(textLocale) }

/** «martes 29 dic», para dentro de una frase. */
fun Resources.shortDateInside(date: LocalDate, today: LocalDate): String {
    val pattern = if (date.year == today.year) R.string.date_pattern_short else R.string.date_pattern_short_year
    return DateTimeFormatter.ofPattern(getString(pattern), textLocale).format(date)
}

/** Con la región del teléfono: en México «10.5 h» y no «10,5 h». El chino tradicional no está traducido. */
internal fun AppLanguage.localeFrom(phone: LocaleList): Locale =
    (0 until phone.size()).map(phone::get).firstOrNull { it.language == tag && it.script != "Hant" } ?: Locale.forLanguageTag(tag)

/** Cambia el idioma de toda la app y vuelve a crear la pantalla. Lo guarda Android o, antes de Android 13, la app. */
fun Activity.setAppLanguage(language: AppLanguage) {
    if (Build.VERSION.SDK_INT >= 33) {
        val manager = getSystemService(LocaleManager::class.java)
        manager.applicationLocales = LocaleList(language.localeFrom(manager.systemLocales))
    } else {
        val locale = language.localeFrom(Resources.getSystem().configuration.locales)
        getSharedPreferences(FILE, Context.MODE_PRIVATE).edit(commit = true) { putString(TAG, locale.toLanguageTag()) }
        (application as KairosApp).onLanguageChanged()
        recreate()
    }
}

/** El mismo contexto con el idioma que se eligió para la app, o igual si sigue al teléfono. */
fun Context.withSavedLanguage(): Context {
    val locale = if (Build.VERSION.SDK_INT >= 33) {
        getSystemService(LocaleManager::class.java).applicationLocales[0]
    } else {
        getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(TAG, null)?.let(Locale::forLanguageTag)
    }
    return locale?.let(::withLocale) ?: this
}

/** Solo cambia el idioma: el tamaño, la letra y el giro siguen siendo los del teléfono. */
internal fun Context.withLocale(locale: Locale): Context =
    createConfigurationContext(Configuration().apply { setLocale(locale) })

/** «30 de diciembre», para dentro de una frase. */
fun Resources.longDate(date: LocalDate): String =
    DateTimeFormatter.ofPattern(getString(R.string.date_pattern_long), textLocale).format(date)

/** «jueves 14 de enero», para dentro de una frase. */
fun Resources.fullDate(date: LocalDate): String =
    DateTimeFormatter.ofPattern(getString(R.string.reminder_date_pattern), textLocale).format(date)

/** «5 nov», para decir cuándo se publicó algo. */
fun Resources.publishedDate(date: LocalDate): String =
    DateTimeFormatter.ofPattern(getString(R.string.date_pattern_published), textLocale).format(date)
