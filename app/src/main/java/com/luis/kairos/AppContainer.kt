package com.luis.kairos

import android.app.ActivityManager
import android.app.ActivityManager.RunningAppProcessInfo
import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.room.Room
import com.luis.kairos.core.classroom.CLASSROOM_SCOPES
import com.luis.kairos.core.classroom.ClassroomClient
import com.luis.kairos.core.classroom.ClassroomConnection
import com.luis.kairos.core.classroom.ClassroomSync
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
import com.luis.kairos.core.data.StudyRepository
import com.luis.kairos.core.data.SubjectRepository
import com.luis.kairos.core.database.KairosDatabase
import com.luis.kairos.core.database.MIGRATION_1_2
import com.luis.kairos.core.database.MIGRATION_2_3
import com.luis.kairos.core.google.GoogleAuth
import com.luis.kairos.core.google.GoogleStatus
import com.luis.kairos.core.google.GoogleStore
import com.luis.kairos.core.google.PlayGoogleAuth
import com.luis.kairos.core.notebook.DeviceNotebookTexts
import com.luis.kairos.core.notebook.HttpNotebookClient
import com.luis.kairos.core.notebook.NOTEBOOK_SCOPES
import com.luis.kairos.core.notebook.NotebookClient
import com.luis.kairos.core.notebook.NotebookConnection
import com.luis.kairos.core.notebook.NotebookUploader
import com.luis.kairos.core.notebook.UploadScheduler
import com.luis.kairos.core.notes.NoteFiles
import com.luis.kairos.core.notes.NoteRepository
import com.luis.kairos.core.reminders.DeviceReminderEffects
import com.luis.kairos.core.reminders.EXAM_REMINDER_TIME
import com.luis.kairos.core.reminders.GoogleUse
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
import kotlinx.coroutines.flow.combine

/** Dependencias de la app, hechas a mano. Hay uno solo y vive en [KairosApp]. */
class AppContainer(
    context: Context,
    // Solo las cambia la app de depuración, para no esperar a las 18:00 ni 25 minutos.
    examReminderTime: () -> LocalTime = { EXAM_REMINDER_TIME },
    phaseMs: (Settings, Phase) -> Long = Settings::phaseMs,
    classroomAuth: GoogleAuth = PlayGoogleAuth(context, CLASSROOM_SCOPES),
    classroomClient: ClassroomClient = HttpClassroomClient(),
    notebookAuth: GoogleAuth = PlayGoogleAuth(context, NOTEBOOK_SCOPES),
    notebookClient: NotebookClient = HttpNotebookClient(),
) {
    /** Para lo que debe terminar aunque se cierre la pantalla que lo pidió. */
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val database =
        Room.databaseBuilder(context, KairosDatabase::class.java, KairosDatabase.FILE_NAME).addMigrations(MIGRATION_1_2, MIGRATION_2_3).build()

    val noteFiles = NoteFiles(context)
    val notes = NoteRepository(database.notes(), database.notebooks(), noteFiles, DeviceClock)
    val subjects = SubjectRepository(database.subjects(), DeviceClock, notes::deleteFilesOf)
    val exams = ExamRepository(database.exams(), DeviceClock)
    val plannedSessions = PlannedSessionRepository(database.plannedSessions(), DeviceClock)
    val study = StudyRepository(database.drafts(), plannedSessions, preferences(context, StudyRepository.FILE_NAME), DeviceClock)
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

    private val classroomStore = GoogleStore(preferences(context, GoogleStore.CLASSROOM_FILE))
    private val notebookStore = GoogleStore(preferences(context, GoogleStore.NOTEBOOK_FILE))

    val classroom = ClassroomConnection(
        classroomAuth,
        classroomClient,
        classroomStore,
        suggestions,
        DeviceClock,
        isShared = notebookStore::uses,
        onLost = { reminderEffects.showLost(GoogleUse.CLASSROOM) },
    )

    val notebook = NotebookConnection(
        notebookAuth,
        notebookClient,
        notebookStore,
        DeviceClock,
        isShared = classroomStore::uses,
        onLost = { reminderEffects.showLost(GoogleUse.NOTEBOOK) },
    )

    val notebookTexts = DeviceNotebookTexts(context)
    val uploader = NotebookUploader(
        notebook,
        database.notes(),
        database.notebooks(),
        noteFiles::file,
        notebookTexts,
        DeviceClock,
        onFailed = reminderEffects::showUploadFailed,
    )
    val uploads = UploadScheduler(context, notebook, uploader)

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
        combine(classroom.state, notebook.state) { classroom, notebook ->
            mapOf(GoogleUse.CLASSROOM to classroom, GoogleUse.NOTEBOOK to notebook)
                .mapNotNull { (use, state) -> state.expiresAt?.takeIf { state.status == GoogleStatus.CONNECTED }?.let { use to it } }
                .toMap()
        },
        study.sessions,
    )

    private fun preferences(context: Context, name: String) =
        PreferenceDataStoreFactory.create(ReplaceFileCorruptionHandler { emptyPreferences() }) {
            context.preferencesDataStoreFile(name)
        }
}

/** Con el cronómetro corriendo y otra app delante, Android la cuenta como servicio y no como visible. */
private fun isAppVisible(): Boolean =
    RunningAppProcessInfo().also(ActivityManager::getMyMemoryState).importance == RunningAppProcessInfo.IMPORTANCE_FOREGROUND
