package com.luis.kairos

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import androidx.core.content.edit
import com.luis.kairos.core.classroom.CLASSROOM_SCOPES
import com.luis.kairos.core.classroom.HttpClassroomClient
import com.luis.kairos.core.google.PlayGoogleAuth
import com.luis.kairos.core.notebook.HttpNotebookClient
import com.luis.kairos.core.notebook.NOTEBOOK_SCOPES
import com.luis.kairos.core.reminders.EXAM_REMINDER_TIME
import com.luis.kairos.core.timer.phaseMs
import java.time.LocalTime
import kotlinx.coroutines.launch

private const val SECONDS = "seconds"
private const val EXAM_TIME = "exam_time"

/** Esperas cortas para probar en el emulador. Se guardan, para que también valgan si el proceso muere. */
private fun Context.debugPrefs() = getSharedPreferences("debug_timer", Context.MODE_PRIVATE)

class DebugKairosApp : KairosApp() {
    /** `null` si no se cambió. */
    var examTime: LocalTime?
        get() = debugPrefs().getString(EXAM_TIME, null)?.let(LocalTime::parse)
        set(value) = debugPrefs().edit(commit = true) { putString(EXAM_TIME, value?.toString()) }

    private val fakeClassroom by lazy { if (usesFakeGoogle()) FakeClassroom(this) else null }
    private val fakeNotebook by lazy { if (usesFakeGoogle()) FakeNotebook(this) else null }

    override fun createContainer() = AppContainer(
        this,
        classroomAuth = fakeClassroom ?: PlayGoogleAuth(this, CLASSROOM_SCOPES),
        classroomClient = fakeClassroom ?: HttpClassroomClient(),
        notebookAuth = fakeNotebook ?: PlayGoogleAuth(this, NOTEBOOK_SCOPES),
        notebookClient = fakeNotebook ?: HttpNotebookClient(),
        phaseMs = { settings, phase ->
            debugPrefs().getInt(SECONDS, 0).takeIf { it > 0 }?.let { it * 1_000L } ?: settings.phaseMs(phase)
        },
        examReminderTime = { examTime ?: EXAM_REMINDER_TIME },
    )
}

/** Controla el cronómetro desde `adb`. Exportado, pero solo la terminal tiene el permiso DUMP. */
class DebugTimerReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.hasExtra(SECONDS)) {
            context.debugPrefs().edit(commit = true) { putInt(SECONDS, intent.getIntExtra(SECONDS, 0)) }
        }
        answer(context) {
            timer.sync()
            when (intent.getStringExtra("do")) {
                "start" -> timer.start()
                "pause" -> timer.pause()
                "resume" -> timer.resume()
                "skip" -> timer.skip()
            }
            val state = timer.state.value
            "${state.phase} ${state.status} sesion=${state.session} " +
                "faltan=${state.remainingMs(SystemClock.elapsedRealtime())}ms de ${state.durationMs}ms"
        }
    }
}

/** Lo que devuelve `work` se ve en la terminal, en `data=`. */
internal fun BroadcastReceiver.answer(context: Context, work: suspend AppContainer.() -> String) {
    val container = (context.applicationContext as KairosApp).container
    val pending = goAsync()
    container.scope.launch {
        try {
            pending.resultData = container.work()
        } finally {
            pending.finish()
        }
    }
}
