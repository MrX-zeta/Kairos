package com.luis.kairos

import android.app.Application
import kotlinx.coroutines.launch

/** Abierta solo para que la app de depuración acorte las fases. */
open class KairosApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = createContainer()
        // Al abrir y con cada cambio de ajustes, el cronómetro se pone al día con lo guardado.
        container.scope.launch { container.settings.settings.collect { container.timer.sync() } }
    }

    protected open fun createContainer() = AppContainer(this)
}
