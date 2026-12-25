package com.luis.kairos

import android.app.Application
import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import com.luis.kairos.core.classroom.setClassroomChecks
import com.luis.kairos.core.data.withSavedLanguage
import com.luis.kairos.core.google.GoogleStatus
import java.util.Locale
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** Abierta solo para que la app de depuración acorte las esperas. */
open class KairosApp : Application() {
    lateinit var container: AppContainer
        private set

    /**
     * De aquí salen los textos fuera de la pantalla: las notificaciones y los exámenes del buscador.
     * Android solo pone el idioma de la app en sus pantallas: sin una abierta, el proceso vuelve al del teléfono.
     */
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
        container.scope.launch {
            container.notes.clean()
            container.uploads.watch()
        }
        container.scope.launch {
            container.classroom.state.map { it.status == GoogleStatus.CONNECTED && it.detectExams }
                .distinctUntilChanged()
                .collect { setClassroomChecks(it) }
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        onLanguageChanged()
    }

    /** La notificación del cronómetro, si se ve, se vuelve a escribir en el idioma nuevo. */
    fun onLanguageChanged() {
        texts = baseContext.withSavedLanguage()
        val locale = resources.configuration.locales[0]
        if (locale == shownLocale) return
        shownLocale = locale
        container.scope.launch { container.timer.sync() }
    }

    protected open fun createContainer() = AppContainer(this)
}
