package com.luis.kairos

import android.app.Activity
import android.app.AlertDialog
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.core.content.edit
import com.luis.kairos.core.classroom.Announcement
import com.luis.kairos.core.classroom.AuthResult
import com.luis.kairos.core.classroom.ClassroomAuth
import com.luis.kairos.core.classroom.ClassroomClient
import com.luis.kairos.core.classroom.ClassroomResult
import com.luis.kairos.core.classroom.Course
import java.time.Duration
import java.time.Instant
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import org.json.JSONObject

private const val FAKE = "fake"
private const val MODE = "mode"
private const val GRANTED = "granted"
private const val ANNOUNCEMENT = "announcement:"

private fun Context.classroomPrefs() = getSharedPreferences("debug_classroom", Context.MODE_PRIVATE)

/** Encendido con `do=on` desde adb; vale al volver a abrir la app. */
internal fun Context.usesFakeClassroom() = classroomPrefs().getBoolean(FAKE, false)

/** Una cuenta y un Classroom de mentira, para recorrerlo todo sin entrar con ninguna. */
class FakeClassroom(private val context: Context) : ClassroomAuth, ClassroomClient {
    private val prefs = context.classroomPrefs()
    private val mode get() = prefs.getString(MODE, null)

    override suspend fun authorize(): AuthResult = when {
        mode == "offline" -> AuthResult.Offline
        mode == "noplay" -> AuthResult.NotAvailable
        prefs.getBoolean(GRANTED, false) -> AuthResult.Granted("mentira")
        else -> AuthResult.NeedsConsent(
            PendingIntent.getActivity(
                context,
                0,
                Intent(context, DebugConsentActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            ),
        )
    }

    override fun resultFrom(data: Intent?): AuthResult = when (data?.getStringExtra(GRANTED)) {
        null -> AuthResult.Cancelled
        "partial" -> AuthResult.Incomplete
        else -> AuthResult.Granted("mentira").also { prefs.edit { putBoolean(GRANTED, true) } }
    }

    override suspend fun forget(token: String) = Unit

    override suspend fun courses(token: String): ClassroomResult<List<Course>> = answer {
        listOf(
            Course("c5", "7A-REDES DE COMPUTADORAS"),
            Course("c4", "Bases de datos - Grupo 702"),
            Course("c3", "Cálculo"),
            Course("c2", "7B Taller de investigación II para la titulación integral"),
            Course("c1", "MAT-101"),
        )
    }

    override suspend fun announcements(token: String, courseId: String): ClassroomResult<List<Announcement>> = answer {
        prefs.all.filterKeys { it.startsWith("$ANNOUNCEMENT$courseId:") }.map { (key, value) ->
            val saved = JSONObject(value as String)
            Announcement(key.substringAfterLast(':'), saved.getString("text"), Instant.parse(saved.getString("at")))
        }
    }

    override suspend fun revoke(token: String): ClassroomResult<Unit> = when (mode) {
        "offline" -> ClassroomResult.Offline
        else -> ClassroomResult.Success(Unit).also { prefs.edit { remove(GRANTED) } }
    }

    private suspend fun <T> answer(value: () -> T): ClassroomResult<T> = when (mode) {
        "slow" -> ClassroomResult.Success(value()).also { delay(3_000) }
        "offline" -> ClassroomResult.Offline
        "blocked" -> ClassroomResult.Forbidden
        "expired" -> ClassroomResult.Unauthorized
        "down" -> ClassroomResult.Unavailable
        else -> ClassroomResult.Success(value())
    }
}

/** Ocupa el lugar de la pantalla de Google. */
class DebugConsentActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        fun answer(value: String?) {
            setResult(RESULT_OK, value?.let { Intent().putExtra(GRANTED, it) })
            finish()
        }
        AlertDialog.Builder(this)
            .setTitle("Google de mentira")
            .setPositiveButton("Aceptar") { _, _ -> answer("all") }
            .setNeutralButton("Solo uno") { _, _ -> answer("partial") }
            .setNegativeButton("Cancelar") { _, _ -> answer(null) }
            .setOnCancelListener { answer(null) }
            .show()
    }
}

/**
 * Controla el Classroom de mentira desde adb. Solo la terminal tiene el permiso DUMP.
 *
 * `do`: `on`, `off`, `mode` (con `mode`: `ok`, `offline`, `noplay`, `blocked`, `expired`, `down` o `slow`),
 * `announce` (con `course`, `id`, `text` y `ago`, en días) o `revoke`, como si se quitara desde Google.
 */
class DebugClassroomReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        context.classroomPrefs().edit(commit = true) {
            when (intent.getStringExtra("do")) {
                "on" -> putBoolean(FAKE, true)
                "off" -> clear()
                "mode" -> putString(MODE, intent.getStringExtra(MODE))
                "revoke" -> remove(GRANTED)
                "announce" -> putString(
                    "$ANNOUNCEMENT${intent.getStringExtra("course")}:${intent.getStringExtra("id")}",
                    JSONObject()
                        .put("text", intent.getStringExtra("text"))
                        .put("at", Instant.now() - Duration.ofDays(intent.getIntExtra("ago", 0).toLong()))
                        .toString(),
                )
            }
        }
        answer(context) { "falso=${context.usesFakeClassroom()} ${classroom.state.first()}" }
    }
}
