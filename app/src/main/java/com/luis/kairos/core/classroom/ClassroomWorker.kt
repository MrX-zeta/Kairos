package com.luis.kairos.core.classroom

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.luis.kairos.KairosApp
import java.time.Duration

private const val WORK_NAME = "classroom"

/** La revisión en segundo plano. Si falla, se intenta en la siguiente. */
class ClassroomWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        (applicationContext as KairosApp).container.classroomSync.sync()
        return Result.success()
    }
}

/** Cada 6 horas y con internet. Volver a encenderla no reinicia la cuenta. */
fun Context.setClassroomChecks(on: Boolean) {
    val work = WorkManager.getInstance(this)
    if (!on) {
        work.cancelUniqueWork(WORK_NAME)
        return
    }
    work.enqueueUniquePeriodicWork(
        WORK_NAME,
        ExistingPeriodicWorkPolicy.KEEP,
        PeriodicWorkRequestBuilder<ClassroomWorker>(Duration.ofHours(6))
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build(),
    )
}
