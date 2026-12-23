package com.luis.kairos.core.timer

import android.app.Service
import android.content.Intent
import android.util.Log
import com.luis.kairos.KairosApp
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/** Solo muestra el cronómetro en la notificación. El tiempo lo llevan [TimerEngine] y la alarma. */
class TimerService : Service() {
    private val scope = MainScope()
    private var updates: Job? = null
    private var subject: String? = null

    override fun onBind(intent: Intent?) = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val container = (application as KairosApp).container
        // Android exige mostrarla enseguida, aunque el nombre de la materia todavía no se haya leído.
        try {
            startForeground(
                TimerNotifications.TIMER_ID,
                container.timerNotifications.timer(container.timer.state.value, subject),
            )
        } catch (e: IllegalStateException) {
            Log.e("KairosTimer", "Android no permitió el servicio en segundo plano", e)
            stopSelf(startId)
            return START_NOT_STICKY
        }
        updates?.cancel()
        updates = scope.launch {
            // Sin intent, Android revivió el servicio en un proceso nuevo: primero hay que leer lo guardado.
            if (intent == null) container.timer.sync()
            combine(
                container.timer.state,
                container.subjects.subjects,
                container.settings.settings,
            ) { state, subjects, settings ->
                subject = subjects.find { it.id == state.subjectId }?.name
                state.takeIf { it.status != TimerStatus.IDLE && settings.timerInNotification }
            }.collect { state ->
                if (state == null) {
                    stopSelf(startId)
                } else {
                    startForeground(TimerNotifications.TIMER_ID, container.timerNotifications.timer(state, subject))
                }
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
