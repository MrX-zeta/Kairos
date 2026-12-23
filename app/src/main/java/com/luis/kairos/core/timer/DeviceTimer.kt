package com.luis.kairos.core.timer

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.RingtoneManager
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.provider.Settings.Global
import android.util.Log
import com.luis.kairos.core.data.SessionRecord
import com.luis.kairos.core.data.Settings
import com.luis.kairos.core.data.SettingsRepository
import com.luis.kairos.core.data.SubjectRepository
import kotlinx.coroutines.flow.first

class DeviceTimerClock(private val context: Context) : TimerClock {
    override fun elapsedMs() = SystemClock.elapsedRealtime()
    override fun wallMs() = System.currentTimeMillis()
    override fun bootCount() = Global.getInt(context.contentResolver, Global.BOOT_COUNT, 0)
}

/** En Android 12 se puede quitar el permiso de alarmas exactas: entonces llega igual, aunque con retraso. */
internal fun AlarmManager.setExactOrClosest(type: Int, atMs: Long, operation: PendingIntent) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || canScheduleExactAlarms()) {
        setExactAndAllowWhileIdle(type, atMs, operation)
    } else {
        setAndAllowWhileIdle(type, atMs, operation)
    }
}

class DeviceTimerEffects(
    private val context: Context,
    private val settings: SettingsRepository,
    private val subjects: SubjectRepository,
    private val notifications: TimerNotifications,
) : TimerEffects {
    private val alarms = context.getSystemService(AlarmManager::class.java)
    private val audio = context.getSystemService(AudioManager::class.java)
    private val manager = context.getSystemService(NotificationManager::class.java)
    private val vibrator = context.getSystemService(Vibrator::class.java)

    override suspend fun apply(state: TimerState) {
        val phaseEnd = TimerReceiver.pendingIntent(context, TimerReceiver.PHASE_END)
        if (state.status == TimerStatus.RUNNING) {
            schedule(state.endsAtMs, phaseEnd)
        } else {
            alarms.cancel(phaseEnd)
        }
        // El servicio se detiene solo: pararlo desde aquí antes de que se muestre cerraría la app.
        if (state.status != TimerStatus.IDLE && settings.settings.first().timerInNotification) startService()
    }

    /**
     * De Android 9 a 11, en reposo solo pasa una alarma exacta cada 9 minutos y la segunda de dos fases cortas
     * llegaría tarde. La de despertador no espera, a cambio de mostrar su ícono.
     */
    private fun schedule(endsAtMs: Long, phaseEnd: PendingIntent) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            // Pide hora de pared; si cambia, el motor vuelve a programarla.
            val wallMs = System.currentTimeMillis() + endsAtMs - SystemClock.elapsedRealtime()
            alarms.setAlarmClock(AlarmManager.AlarmClockInfo(wallMs, openApp(context)), phaseEnd)
        } else {
            alarms.setExactOrClosest(AlarmManager.ELAPSED_REALTIME_WAKEUP, endsAtMs, phaseEnd)
        }
    }

    private fun startService() {
        try {
            context.startForegroundService(Intent(context, TimerService::class.java))
        } catch (e: IllegalStateException) {
            // Android 12 o más lo prohíbe a veces en segundo plano. La alarma sigue; solo falta la notificación.
            Log.e("KairosTimer", "No se pudo mostrar el cronómetro en la notificación", e)
        }
    }

    override suspend fun onPhaseEnded(ended: SessionRecord, next: TimerState) {
        val current = settings.settings.first()
        if (current.notifyPhaseChange) {
            val subject = subjects.subjects.first().find { it.id == next.subjectId }?.name
            notifications.showPhaseEnded(ended, next, subject)
        }
        ring(current)
    }

    /** Sonido y vibración son ajustes propios, así que no dependen del canal ni del aviso. */
    private fun ring(settings: Settings) {
        val doNotDisturb = manager.currentInterruptionFilter > NotificationManager.INTERRUPTION_FILTER_ALL
        if (doNotDisturb) return
        // Desde Android 17, en segundo plano solo se garantiza el audio de alarma.
        val usage = if (Build.VERSION.SDK_INT >= 37) AudioAttributes.USAGE_ALARM else AudioAttributes.USAGE_NOTIFICATION
        val attributes = AudioAttributes.Builder().setUsage(usage).build()
        // En silencio y en vibración, Android deja en 0 el volumen de las notificaciones.
        if (settings.sound && audio.getStreamVolume(AudioManager.STREAM_NOTIFICATION) > 0) {
            val sound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            RingtoneManager.getRingtone(context, sound)?.apply {
                audioAttributes = attributes
                play()
            }
        }
        if (settings.vibrate && audio.ringerMode != AudioManager.RINGER_MODE_SILENT) {
            val pulses = VibrationEffect.createWaveform(longArrayOf(0, 300, 200, 300), -1)
            // La variante nueva pide Android 13; esta sirve en todos y deja vibrar en segundo plano.
            @Suppress("DEPRECATION")
            vibrator.vibrate(pulses, attributes)
        }
    }
}
