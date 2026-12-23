package com.luis.kairos

import android.app.Application
import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import com.luis.kairos.core.data.withSavedLanguage
import java.util.Locale
import kotlinx.coroutines.launch

/** Abierta solo para que la app de depuración acorte las esperas. */
open class KairosApp : Application() {
    lateinit var container: AppContainer
        private set

    /** De aquí salen los textos fuera de la pantalla: las notificaciones y los exámenes del buscador. */
    private var texts: Context? = null
    private var shownLocale: Locale? = null

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(base)
        texts = base.withSavedLanguage()
    }

    override fun getResources(): Resources = texts?.resources ?: super.getResources()

    override fun onCreate() {
        super.onCreate()
        shownLocale = resources.configuration.locales[0]
        container = createContainer()
        // Al abrir y con cada cambio de ajustes, el cronómetro se pone al día con lo guardado.
        container.scope.launch { container.settings.settings.collect { container.timer.sync() } }
        container.scope.launch { container.reminders.watch() }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (resources.configuration.locales[0] != shownLocale) onLanguageChanged()
    }

    /** La notificación del cronómetro, si se ve, se vuelve a escribir en el idioma nuevo. */
    fun onLanguageChanged() {
        texts = baseContext.withSavedLanguage()
        shownLocale = resources.configuration.locales[0]
        container.scope.launch { container.timer.sync() }
    }

    protected open fun createContainer() = AppContainer(this)
}
