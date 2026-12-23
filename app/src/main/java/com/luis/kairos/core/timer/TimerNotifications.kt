package com.luis.kairos.core.timer

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.text.format.DateUtils
import androidx.annotation.StringRes
import androidx.core.app.NotificationCompat
import com.luis.kairos.MainActivity
import com.luis.kairos.R
import com.luis.kairos.core.data.Phase
import com.luis.kairos.core.data.SessionRecord

/** Las dos notificaciones del cronómetro: la fija y la de cambio de fase. */
class TimerNotifications(private val context: Context) {
    private val manager = context.getSystemService(NotificationManager::class.java)

    init {
        val phaseChange = NotificationChannel(
            PHASE_CHANNEL,
            context.getString(R.string.timer_phase_channel),
            NotificationManager.IMPORTANCE_DEFAULT,
        )
        // Sonido y vibración son ajustes de Kairos: los reproduce DeviceTimerEffects.
        phaseChange.setSound(null, null)
        phaseChange.enableVibration(false)
        manager.createNotificationChannels(
            listOf(
                NotificationChannel(
                    TIMER_CHANNEL,
                    context.getString(R.string.timer_channel),
                    NotificationManager.IMPORTANCE_LOW,
                ),
                phaseChange,
            ),
        )
    }

    /** La cuenta regresiva la lleva Android: solo se vuelve a mostrar si algo cambia. */
    fun timer(state: TimerState, subject: String?): Notification {
        val leftMs = state.remainingMs(SystemClock.elapsedRealtime())
        val running = state.status == TimerStatus.RUNNING
        return builder(TIMER_CHANNEL)
            .setContentTitle(
                context.getString(
                    when (state.phase) {
                        Phase.FOCUS -> R.string.timer_focus
                        Phase.SHORT_BREAK -> R.string.timer_short_break
                        Phase.LONG_BREAK -> R.string.timer_long_break
                    },
                ),
            )
            .setContentText(
                when (state.phase) {
                    Phase.FOCUS ->
                        if (subject == null) context.getString(R.string.timer_session, state.session)
                        else context.getString(R.string.timer_subject_session, subject, state.session)
                    Phase.SHORT_BREAK -> context.getString(R.string.timer_next_session, state.session)
                    Phase.LONG_BREAK -> context.getString(R.string.timer_cycle_done)
                },
            )
            .setSubText(
                if (running) context.getString(R.string.timer_running)
                else context.getString(R.string.timer_paused, DateUtils.formatElapsedTime(leftMs / 1000)),
            )
            .setWhen(System.currentTimeMillis() + leftMs)
            .setShowWhen(running)
            .setUsesChronometer(running)
            .setChronometerCountDown(running)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .addAction(
                if (running) action(R.string.timer_pause, TimerReceiver.PAUSE)
                else action(R.string.timer_resume, TimerReceiver.RESUME),
            )
            .addAction(
                action(
                    if (state.phase == Phase.FOCUS) R.string.timer_rest else R.string.timer_concentrate,
                    TimerReceiver.SKIP + state.phase.name,
                ),
            )
            .build()
    }

    fun showPhaseEnded(ended: SessionRecord, next: TimerState, subject: String?) {
        val text = when {
            ended.phase == Phase.LONG_BREAK -> context.getString(R.string.timer_cycle_done)
            next.status == TimerStatus.IDLE -> context.getString(R.string.timer_tap_to_continue)
            next.phase == Phase.SHORT_BREAK -> context.getString(R.string.timer_starts_short_break)
            next.phase == Phase.LONG_BREAK -> context.getString(R.string.timer_starts_long_break)
            subject == null -> context.getString(R.string.timer_starts_session, next.session)
            else -> context.getString(R.string.timer_starts_subject_session, next.session, subject)
        }
        val notification = builder(PHASE_CHANNEL)
            .setContentTitle(
                context.getString(
                    if (ended.phase == Phase.FOCUS) R.string.timer_focus_ended else R.string.timer_break_ended,
                ),
            )
            .setContentText(text)
            .setWhen(ended.endedAt.toEpochMilli())
            .setAutoCancel(true)
            .build()
        // Sin permiso de notificaciones, Android simplemente no la muestra.
        manager.notify(PHASE_ID, notification)
    }

    private fun builder(channel: String) = NotificationCompat.Builder(context, channel)
        .setSmallIcon(R.drawable.ic_notification)
        .setColor(context.getColor(R.color.launch_background))
        .setContentIntent(
            PendingIntent.getActivity(
                context,
                0,
                Intent(context, MainActivity::class.java).setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_IMMUTABLE,
            ),
        )

    // Sin ícono: la plantilla del sistema no lo dibuja desde Android 7.
    private fun action(@StringRes title: Int, order: String) = NotificationCompat.Action.Builder(
        null,
        context.getString(title),
        TimerReceiver.pendingIntent(context, order),
    ).build()

    companion object {
        const val TIMER_ID = 1
        private const val PHASE_ID = 2
        private const val TIMER_CHANNEL = "timer"
        private const val PHASE_CHANNEL = "phase_change"
    }
}
