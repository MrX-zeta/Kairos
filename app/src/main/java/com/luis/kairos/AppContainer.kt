package com.luis.kairos

import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.room.Room
import com.luis.kairos.core.data.DeviceClock
import com.luis.kairos.core.data.ExamRepository
import com.luis.kairos.core.data.PlannedSessionRepository
import com.luis.kairos.core.data.SessionLogRepository
import com.luis.kairos.core.data.SettingsRepository
import com.luis.kairos.core.data.SubjectRepository
import com.luis.kairos.core.database.KairosDatabase

/** Dependencias de la app, hechas a mano. Hay uno solo y vive en [KairosApp]. */
class AppContainer(context: Context) {
    private val database =
        Room.databaseBuilder(context, KairosDatabase::class.java, KairosDatabase.FILE_NAME).build()

    val subjects = SubjectRepository(database.subjects(), DeviceClock)
    val exams = ExamRepository(database.exams(), DeviceClock)
    val plannedSessions = PlannedSessionRepository(database.plannedSessions(), DeviceClock)
    val sessionLog = SessionLogRepository(database.sessionLog(), DeviceClock)
    val settings = SettingsRepository(
        PreferenceDataStoreFactory.create(ReplaceFileCorruptionHandler { emptyPreferences() }) {
            context.preferencesDataStoreFile(SettingsRepository.FILE_NAME)
        },
    )
}
