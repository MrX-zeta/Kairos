package com.luis.kairos

import android.app.ActivityManager
import android.app.ActivityManager.RunningAppProcessInfo
import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.room.Room
import com.luis.kairos.core.classroom.ClassroomAuth
import com.luis.kairos.core.classroom.ClassroomClient
import com.luis.kairos.core.classroom.ClassroomConnection
import com.luis.kairos.core.classroom.ClassroomStatus
import com.luis.kairos.core.classroom.ClassroomStore
import com.luis.kairos.core.classroom.ClassroomSync
import com.luis.kairos.core.classroom.GoogleClassroomAuth
import com.luis.kairos.core.classroom.HttpClassroomClient
import com.luis.kairos.core.data.DeviceClock
import com.luis.kairos.core.data.ExamRepository
import com.luis.kairos.core.data.ExamSuggestionRepository
import com.luis.kairos.core.data.Phase
import com.luis.kairos.core.data.PlannedSessionRepository
import com.luis.kairos.core.data.SearchRepository
import com.luis.kairos.core.data.SessionLogRepository
import com.luis.kairos.core.data.Settings
import com.luis.kairos.core.data.SettingsRepository
import com.luis.kairos.core.data.SubjectRepository
import com.luis.kairos.core.database.KairosDatabase
import com.luis.kairos.core.database.MIGRATION_1_2
import com.luis.kairos.core.reminders.DeviceReminderEffects
import com.luis.kairos.core.reminders.EXAM_REMINDER_TIME
import com.luis.kairos.core.reminders.ReminderScheduler
import com.luis.kairos.core.reminders.ReminderStore
import com.luis.kairos.core.timer.DeviceTimerClock
import com.luis.kairos.core.timer.DeviceTimerEffects
import com.luis.kairos.core.timer.TimerEngine
import com.luis.kairos.core.timer.TimerNotifications
import com.luis.kairos.core.timer.TimerStore
import com.luis.kairos.core.timer.phaseMs
import java.time.LocalTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.map

/** Dependencias de la app, hechas a mano. Hay uno solo y vive en [KairosApp]. */
class AppContainer(
    context: Context,
    // Solo las cambia la app de depuración, para no esperar a las 18:00 ni 25 minutos.
    examReminderTime: () -> LocalTime = { EXAM_REMINDER_TIME },
    phaseMs: (Settings, Phase) -> Long = Settings::phaseMs,
    classroomAuth: ClassroomAuth = GoogleClassroomAuth(context),
    classroomClient: ClassroomClient = HttpClassroomClient(),
) {
    /** Para lo que debe terminar aunque se cierre la pantalla que lo pidió. */
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val database =
        Room.databaseBuilder(context, KairosDatabase::class.java, KairosDatabase.FILE_NAME).addMigrations(MIGRATION_1_2).build()

    val subjects = SubjectRepository(database.subjects(), DeviceClock)
    val exams = ExamRepository(database.exams(), DeviceClock)
    val plannedSessions = PlannedSessionRepository(database.plannedSessions(), DeviceClock)
    val sessionLog = SessionLogRepository(database.sessionLog(), DeviceClock)
    val search = SearchRepository(subjects.subjects, exams.upcoming(), database.searchRecents(), DeviceClock) {
        context.getString(R.string.search_exam, it)
    }
    val settings = SettingsRepository(preferences(context, SettingsRepository.FILE_NAME))
    val suggestions = ExamSuggestionRepository(database.suggestions(), DeviceClock)
    val timerNotifications = TimerNotifications(context)
    val timer = TimerEngine(
        TimerStore(preferences(context, TimerStore.FILE_NAME)),
        settings,
        sessionLog,
        DeviceTimerClock(context),
        DeviceTimerEffects(context, settings, subjects, timerNotifications),
        phaseMs,
    )
    private val reminderEffects = DeviceReminderEffects(context)

    val classroom = ClassroomConnection(
        classroomAuth,
        classroomClient,
        ClassroomStore(preferences(context, ClassroomStore.FILE_NAME)),
        suggestions,
        DeviceClock,
        onLost = reminderEffects::showClassroomLost,
    )

    val classroomSync = ClassroomSync(
        classroom,
        subjects.courseLinks,
        suggestions,
        DeviceClock,
        visible = ::isAppVisible,
        onFound = reminderEffects::showSuggestions,
    )

    val reminders = ReminderScheduler(
        exams,
        plannedSessions,
        settings.settings,
        ReminderStore(preferences(context, ReminderStore.FILE_NAME)),
        DeviceClock,
        reminderEffects,
        examReminderTime,
        classroom.state.map { if (it.status == ClassroomStatus.CONNECTED) it.expiresAt else null },
    )

    private fun preferences(context: Context, name: String) =
        PreferenceDataStoreFactory.create(ReplaceFileCorruptionHandler { emptyPreferences() }) {
            context.preferencesDataStoreFile(name)
        }
}

/** Con el cronómetro corriendo y otra app delante, Android la cuenta como servicio y no como visible. */
private fun isAppVisible(): Boolean =
    RunningAppProcessInfo().also(ActivityManager::getMyMemoryState).importance == RunningAppProcessInfo.IMPORTANCE_FOREGROUND
