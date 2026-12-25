package com.luis.kairos.core.reminders

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.text.format.DateFormat
import androidx.core.app.NotificationCompat
import com.luis.kairos.MainActivity
import com.luis.kairos.R
import com.luis.kairos.core.data.Exam
import com.luis.kairos.core.data.ExamSuggestion
import com.luis.kairos.core.data.longDate
import com.luis.kairos.core.data.shortDate
import com.luis.kairos.core.data.textLocale
import com.luis.kairos.core.timer.launchWith
import com.luis.kairos.core.timer.setExactOrClosest
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Acción del `Intent` al tocar el aviso de un examen; también es su canal. */
const val ACTION_EXAMS = "exams"

/** Lo mismo para una sesión programada. Lleva [EXTRA_SUBJECT_ID]. */
const val ACTION_SESSION = "planned_sessions"

/** Lo mismo para volver a conectar Classroom. */
const val ACTION_CLASSROOM = "classroom"

/** Lo mismo para Gemini Notebook. */
const val ACTION_NOTEBOOK = "notebook"

/** Apuntes que no se pudieron subir. Lleva [EXTRA_SUBJECT_ID] y usa el canal de Gemini Notebook. */
const val ACTION_NOTES = "notes"

/** Lo mismo cuando solo falló el plan: abre «Repaso listo». */
const val ACTION_PLAN = "plan"

/** Id de la materia, en el `Intent` del aviso de una sesión programada y en el de sus apuntes. */
const val EXTRA_SUBJECT_ID = "com.luis.kairos.SUBJECT_ID"

private val GoogleUse.action get() = if (this == GoogleUse.CLASSROOM) ACTION_CLASSROOM else ACTION_NOTEBOOK

class DeviceReminderEffects(private val context: Context) : ReminderEffects {
    private val alarms = context.getSystemService(AlarmManager::class.java)
    private val manager = context.getSystemService(NotificationManager::class.java)

    init {
        manager.createNotificationChannels(
            listOf(
                ACTION_EXAMS to R.string.reminder_exams_channel,
                ACTION_SESSION to R.string.reminder_sessions_channel,
                ACTION_CLASSROOM to R.string.classroom,
                ACTION_NOTEBOOK to R.string.notebook,
            )
                .map { (id, name) ->
                    NotificationChannel(id, context.getString(name), NotificationManager.IMPORTANCE_DEFAULT)
                },
        )
    }

    override fun schedule(at: Instant?) {
        val alarm = PendingIntent.getBroadcast(
            context,
            0,
            Intent(context, ReminderReceiver::class.java).putExtra(ReminderReceiver.AT, at?.toEpochMilli() ?: 0),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        if (at == null) {
            alarms.cancel(alarm)
        } else {
            alarms.setExactOrClosest(AlarmManager.RTC_WAKEUP, at.toEpochMilli(), alarm)
        }
    }

    private fun openApp() = Intent(context, MainActivity::class.java).setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)

    /** Google dejó de aceptar el permiso. Ocupa el lugar del aviso de que iba a vencer. */
    fun showLost(use: GoogleUse) = notify(
        use.action,
        0,
        context.getString(if (use == GoogleUse.CLASSROOM) R.string.classroom_lost_title else R.string.notebook_lost_title),
        context.getString(if (use == GoogleUse.CLASSROOM) R.string.classroom_lost_text else R.string.notebook_lost_text),
        openApp(),
    )

    /** Un solo aviso, que abre donde se lee el motivo: los apuntes de una materia o, con [count] en 0, su plan. */
    fun showUploadFailed(subjectId: Long, count: Int) = notify(
        if (count == 0) ACTION_PLAN else ACTION_NOTES,
        0,
        if (count == 0) context.getString(R.string.notes_plan_failed) else context.resources.getQuantityString(R.plurals.notes_upload_failed, count, count),
        context.getString(R.string.notes_upload_failed_notice),
        openApp().putExtra(EXTRA_SUBJECT_ID, subjectId),
        channel = ACTION_NOTEBOOK,
    )

    /** Un solo aviso para todos, sin el texto del anuncio. Se toca y abre Exámenes. */
    fun showSuggestions(suggestions: List<ExamSuggestion>) {
        val first = suggestions.firstOrNull() ?: return
        val resources = context.resources
        val single = suggestions.size == 1
        notify(
            ACTION_EXAMS,
            // Los exámenes empiezan en 1.
            0,
            if (single) {
                context.getString(R.string.suggestion_notice, first.subject.name)
            } else {
                resources.getQuantityString(R.plurals.suggestion_notices, suggestions.size, suggestions.size)
            },
            if (single) resources.shortDate(first.date) else context.getString(R.string.suggestion_notices_text),
            openApp(),
        )
    }

    override fun show(reminder: Reminder) {
        val open = openApp()
        when (reminder) {
            is Reminder.OfExam -> {
                val title = if (reminder.daysBefore == 1) R.string.reminder_exam_tomorrow else R.string.reminder_exam_week
                notify(
                    ACTION_EXAMS,
                    reminder.exam.id,
                    context.getString(title, reminder.exam.subject.name),
                    reminder.exam.dateText(),
                    open,
                )
            }
            is Reminder.OfSession -> {
                val session = reminder.session
                notify(
                    ACTION_SESSION,
                    session.id,
                    context.getString(R.string.reminder_session, session.subject.name),
                    if (reminder.study) {
                        context.getString(R.string.reminder_study, context.getString(R.string.study_word))
                    } else {
                        context.resources.getQuantityString(R.plurals.reminder_session_count, session.count, session.count)
                    },
                    open.putExtra(EXTRA_SUBJECT_ID, session.subject.id),
                )
            }
            is Reminder.OfAccount -> notify(
                reminder.use.action,
                0,
                context.getString(
                    if (reminder.use == GoogleUse.CLASSROOM) R.string.classroom_expiry_title else R.string.notebook_expiry_title,
                ),
                context.getString(R.string.classroom_expiry_text, context.resources.longDate(reminder.expiresAt.atZone(ZoneId.systemDefault()).toLocalDate())),
                open,
            )
        }
    }

    /** `kind` es a la vez etiqueta, acción y casi siempre canal: un examen y una sesión con el mismo id no se pisan. */
    private fun notify(kind: String, id: Long, title: String, text: String, open: Intent, channel: String = kind) {
        val tap = PendingIntent.getActivity(
            context,
            id.toInt(),
            open.setAction(kind),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(context.getColor(R.color.launch_background))
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(tap)
            .setAutoCancel(true)
            .build()
        manager.notify(kind, id.toInt(), notification)
    }

    private fun Exam.dateText(): String {
        val locale = context.resources.textLocale
        val day = DateTimeFormatter.ofPattern(context.getString(R.string.reminder_date_pattern), locale)
            .format(date)
            .replaceFirstChar { it.titlecase(locale) }
        val start = start ?: return context.getString(R.string.reminder_exam_date, day)
        val hour = if (DateFormat.is24HourFormat(context)) "Hm" else "hm"
        val time = DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, hour), locale)
            .format(start)
            // «9:00 a. m.» ya trae el punto final.
            .removeSuffix(".")
        return context.getString(R.string.reminder_exam_date_time, day, time)
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val at = Instant.ofEpochMilli(intent.getLongExtra(AT, 0))
        launchWith(context) { reminders.ring(at) }
    }

    companion object {
        const val AT = "at"
    }
}
