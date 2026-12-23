package com.luis.kairos

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import androidx.core.content.edit
import com.luis.kairos.core.timer.phaseMs
import kotlinx.coroutines.launch

/** Fases cortas para probar en el emulador. Se guardan, para que también valgan si el proceso muere. */
private const val SECONDS = "seconds"

private fun Context.debugTimer() = getSharedPreferences("debug_timer", Context.MODE_PRIVATE)

class DebugKairosApp : KairosApp() {
    override fun createContainer() = AppContainer(this) { settings, phase ->
        debugTimer().getInt(SECONDS, 0).takeIf { it > 0 }?.let { it * 1_000L } ?: settings.phaseMs(phase)
    }
}

/** Controla el cronómetro desde `adb`. Exportado, pero solo la terminal tiene el permiso DUMP. */
class DebugTimerReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val timer = (context.applicationContext as KairosApp).container.timer
        if (intent.hasExtra(SECONDS)) {
            context.debugTimer().edit(commit = true) { putInt(SECONDS, intent.getIntExtra(SECONDS, 0)) }
        }
        val pending = goAsync()
        (context.applicationContext as KairosApp).container.scope.launch {
            try {
                timer.sync()
                when (intent.getStringExtra("do")) {
                    "start" -> timer.start()
                    "pause" -> timer.pause()
                    "resume" -> timer.resume()
                    "skip" -> timer.skip()
                }
                val state = timer.state.value
                pending.resultData = "${state.phase} ${state.status} sesion=${state.session} " +
                    "faltan=${state.remainingMs(SystemClock.elapsedRealtime())}ms de ${state.durationMs}ms"
            } finally {
                pending.finish()
            }
        }
    }
}
