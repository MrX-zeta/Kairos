package com.luis.kairos.core.notebook

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.luis.kairos.KairosApp
import com.luis.kairos.core.google.GoogleStatus
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first

private const val WORK_NAME = "notebook"

/** Android espera cada vez más entre intentos: para el quinto ya pasó un cuarto de hora. */
private const val MAX_TRIES = 5

/** La subida en segundo plano. Android la vuelve a empezar si la corta, si se cierra la app o si se reinicia el teléfono. */
class NotebookWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val done = (applicationContext as KairosApp).container.uploader.run(lastTry = runAttemptCount >= MAX_TRIES)
        return if (done) Result.success() else Result.retry()
    }
}

/** Decide cuándo se sube: al agregar apuntes, al conectar la cuenta, al cambiar lo del wifi y al pedirlo. */
class UploadScheduler(private val context: Context, private val connection: NotebookConnection, private val uploader: NotebookUploader) {
    suspend fun watch() {
        var wifiBefore: Boolean? = null
        combine(connection.state, uploader.unfinished) { state, last -> Triple(state.status == GoogleStatus.CONNECTED, state.wifiOnly, last) }
            .distinctUntilChanged()
            .collect { (connected, wifiOnly, last) ->
                when {
                    !connected -> WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
                    last == null -> Unit
                    // Al abrir la app, la que ya esperaba su turno lo conserva.
                    wifiBefore == null -> start(wifiOnly, ExistingWorkPolicy.KEEP)
                    wifiBefore != wifiOnly -> start(wifiOnly, ExistingWorkPolicy.REPLACE)
                    else -> start(wifiOnly)
                }
                wifiBefore = wifiOnly
            }
    }

    /** Lo que falló, de una materia o de todas, y lo que esperaba. */
    suspend fun retry(subjectId: Long? = null) {
        uploader.retry(subjectId)
        startNow()
    }

    /** Lo que quitó en Gemini Notebook. */
    suspend fun uploadAgain(subjectId: Long) {
        uploader.uploadAgain(subjectId)
        startNow()
    }

    private suspend fun startNow() {
        val state = connection.state.first()
        if (state.status == GoogleStatus.CONNECTED) start(state.wifiOnly)
    }

    /** Si ya está subiendo, no se corta: la nueva va después, por si la primera no alcanzó a ver lo último. */
    private fun start(
        wifiOnly: Boolean,
        policy: ExistingWorkPolicy = if (uploader.active.value) ExistingWorkPolicy.APPEND_OR_REPLACE else ExistingWorkPolicy.REPLACE,
    ) {
        val network = if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED
        WorkManager.getInstance(context).enqueueUniqueWork(
            WORK_NAME,
            policy,
            OneTimeWorkRequestBuilder<NotebookWorker>()
                .setConstraints(Constraints.Builder().setRequiredNetworkType(network).build())
                .build(),
        )
    }
}
