package com.luis.kairos.core.timer

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.luis.kairos.AppContainer
import com.luis.kairos.KairosApp
import com.luis.kairos.core.data.Phase
import kotlinx.coroutines.launch

/** La alarma de fin de fase y los botones de la notificación. */
class TimerReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val order = intent.action ?: return
        launchWith(context) {
            when (order) {
                PHASE_END -> timer.sync()
                PAUSE -> timer.pause()
                RESUME -> timer.resume()
                else -> Phase.entries.find { order == SKIP + it.name }?.let { timer.skip(from = it) }
            }
        }
    }

    companion object {
        const val PHASE_END = "phase_end"
        const val PAUSE = "pause"
        const val RESUME = "resume"

        /** Va seguida de la fase que se deja, para que un segundo toque no salte otra. */
        const val SKIP = "skip_"

        fun pendingIntent(context: Context, order: String): PendingIntent = PendingIntent.getBroadcast(
            context,
            0,
            Intent(context, TimerReceiver::class.java).setAction(order),
            PendingIntent.FLAG_IMMUTABLE,
        )
    }
}

/** Reinicio, actualización de la app y cambio de hora o de zona: el cronómetro y los avisos se ponen al día. */
class SystemEventReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in EVENTS) return
        launchWith(context) {
            timer.sync()
            reminders.sync()
        }
    }

    private companion object {
        val EVENTS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
        )
    }
}

/** Termina el trabajo fuera de `onReceive`: hasta `finish`, Android no duerme ni cierra el proceso. */
internal fun BroadcastReceiver.launchWith(context: Context, work: suspend AppContainer.() -> Unit) {
    val container = (context.applicationContext as KairosApp).container
    val pending = goAsync()
    container.scope.launch {
        try {
            container.work()
        } finally {
            pending.finish()
        }
    }
}
