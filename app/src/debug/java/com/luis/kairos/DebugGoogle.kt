package com.luis.kairos

import android.accounts.AccountManager
import android.app.Activity
import android.app.AlertDialog
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.core.content.edit
import com.luis.kairos.core.classroom.Announcement
import com.luis.kairos.core.classroom.ClassroomClient
import com.luis.kairos.core.classroom.Course
import com.luis.kairos.core.google.AuthResult
import com.luis.kairos.core.google.GoogleAuth
import com.luis.kairos.core.google.GoogleResult
import com.luis.kairos.core.notebook.Notebook
import com.luis.kairos.core.notebook.NotebookClient
import com.luis.kairos.core.reminders.GoogleUse
import java.time.Duration
import java.time.Instant
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import org.json.JSONObject

private const val FAKE = "fake"
private const val MODE = "mode:"
private const val GRANTED = "granted:"
private const val ANNOUNCEMENT = "announcement:"
private const val NOTEBOOK = "notebook:"
private const val ANSWER = "answer"
private const val GRANT = "grant"

private fun Context.googlePrefs() = getSharedPreferences("debug_google", Context.MODE_PRIVATE)

/** Encendido con `do=on` desde adb; vale al volver a abrir la app. */
internal fun Context.usesFakeGoogle() = googlePrefs().getBoolean(FAKE, false)

/**
 * Google de mentira, para recorrerlo todo sin entrar con ninguna cuenta. Como el de verdad, guarda un permiso
 * por cuenta y por uso, y quitar uno los quita todos en esa cuenta.
 */
abstract class FakeGoogle(private val context: Context, private val use: GoogleUse) : GoogleAuth {
    protected val prefs = context.googlePrefs()
    protected val mode get() = prefs.getString("$MODE$use", null)

    override fun picker() = Intent(context, DebugConsentActivity::class.java)

    override suspend fun authorize(account: String?): AuthResult {
        // Sin cuenta, la última que entró: así responde Google a las conexiones viejas.
        val grant = "$GRANTED$use:${account ?: prefs.getString("last", "")}"
        return when {
            mode == "offline" -> AuthResult.Offline
            mode == "noplay" -> AuthResult.NotAvailable
            prefs.getBoolean(grant, false) -> AuthResult.Granted(grant)
            else -> AuthResult.NeedsConsent(
                PendingIntent.getActivity(
                    context,
                    use.ordinal,
                    Intent(context, DebugConsentActivity::class.java).putExtra(GRANT, grant),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                ),
            )
        }
    }

    override fun resultFrom(data: Intent?): AuthResult = when (data?.getStringExtra(ANSWER)) {
        null -> AuthResult.Cancelled
        "partial" -> AuthResult.Incomplete
        else -> {
            val grant = data.getStringExtra(GRANT).orEmpty()
            prefs.edit {
                putBoolean(grant, true)
                putString("last", grant.substringAfterLast(':'))
            }
            AuthResult.Granted(grant)
        }
    }

    override suspend fun forget(token: String) = Unit

    protected fun revokeAll(token: String): GoogleResult<Unit> {
        if (mode == "offline") return GoogleResult.Offline
        prefs.edit { GoogleUse.entries.forEach { remove("$GRANTED$it:${token.substringAfterLast(':')}") } }
        return GoogleResult.Success(Unit)
    }

    protected suspend fun <T> answer(value: () -> T): GoogleResult<T> = when (mode) {
        "slow" -> GoogleResult.Success(value()).also { delay(3_000) }
        "offline" -> GoogleResult.Offline
        "blocked" -> GoogleResult.Forbidden("PERMISSION_DENIED")
        "off" -> GoogleResult.Forbidden("SERVICE_DISABLED")
        "expired" -> GoogleResult.Unauthorized
        "unopened" -> GoogleResult.Unavailable(404, "NOT_FOUND")
        "down" -> GoogleResult.Unavailable(503, "UNAVAILABLE")
        else -> GoogleResult.Success(value())
    }
}

class FakeClassroom(context: Context) : FakeGoogle(context, GoogleUse.CLASSROOM), ClassroomClient {
    override suspend fun courses(token: String): GoogleResult<List<Course>> = answer {
        listOf(
            Course("c5", "7A-REDES DE COMPUTADORAS"),
            Course("c4", "Bases de datos - Grupo 702"),
            Course("c3", "Cálculo"),
            Course("c2", "7B Taller de investigación II para la titulación integral"),
            Course("c1", "MAT-101"),
        )
    }

    override suspend fun announcements(token: String, courseId: String): GoogleResult<List<Announcement>> = answer {
        prefs.all.filterKeys { it.startsWith("$ANNOUNCEMENT$courseId:") }.map { (key, value) ->
            val saved = JSONObject(value as String)
            Announcement(key.substringAfterLast(':'), saved.getString("text"), Instant.parse(saved.getString("at")))
        }
    }

    override suspend fun revoke(token: String) = revokeAll(token)
}

class FakeNotebook(context: Context) : FakeGoogle(context, GoogleUse.NOTEBOOK), NotebookClient {
    override suspend fun notebooks(token: String): GoogleResult<List<Notebook>> =
        // La escolar no puede usar los cuadernos.
        if ("escuela" in token) {
            GoogleResult.Forbidden("WORKSPACE_ACCOUNT_NOT_SUPPORTED")
        } else {
            answer { prefs.all.filterKeys { it.startsWith(NOTEBOOK) }.map { (key, name) -> Notebook(key.substringAfter(NOTEBOOK), "$name") } }
        }

    override suspend fun revoke(token: String) = revokeAll(token)
}

/** Ocupa el lugar del selector de cuentas y, con [GRANT], el de la pantalla de Google. */
class DebugConsentActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        fun answer(data: Intent?) {
            setResult(RESULT_OK, data)
            finish()
        }
        val grant = intent.getStringExtra(GRANT)
        val dialog = AlertDialog.Builder(this).setOnCancelListener { answer(null) }
        if (grant == null) {
            val accounts = arrayOf("escuela@mentira", "personal@mentira")
            dialog.setTitle("Elige una cuenta").setItems(accounts) { _, index ->
                answer(Intent().putExtra(AccountManager.KEY_ACCOUNT_NAME, accounts[index]))
            }
        } else {
            fun reply(value: String) = answer(Intent().putExtra(ANSWER, value).putExtra(GRANT, grant))
            dialog.setTitle("Google de mentira").setMessage(grant.substringAfter(':'))
                .setPositiveButton("Aceptar") { _, _ -> reply("all") }
                .setNeutralButton("Solo uno") { _, _ -> reply("partial") }
                .setNegativeButton("Cancelar") { _, _ -> answer(null) }
        }
        dialog.show()
    }
}

/**
 * Controla el Google de mentira desde adb. Solo la terminal tiene el permiso DUMP.
 *
 * `do`: `on`, `off`, `mode` (con `mode`: `ok`, `offline`, `noplay`, `blocked`, `off`, `expired`, `unopened`, `down` o
 * `slow`, y `use`: `CLASSROOM`, si no se dice, o `NOTEBOOK`), `announce` (con `course`, `id`, `text` y `ago`, en
 * días) o `revoke`, como si se quitara desde Google.
 */
class DebugGoogleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val prefs = context.googlePrefs()
        prefs.edit(commit = true) {
            when (intent.getStringExtra("do")) {
                "on" -> putBoolean(FAKE, true)
                "off" -> clear()
                "mode" -> putString("$MODE${intent.getStringExtra("use") ?: GoogleUse.CLASSROOM}", intent.getStringExtra("mode"))
                "revoke" -> prefs.all.keys.filter { it.startsWith(GRANTED) }.forEach(::remove)
                "announce" -> putString(
                    "$ANNOUNCEMENT${intent.getStringExtra("course")}:${intent.getStringExtra("id")}",
                    JSONObject()
                        .put("text", intent.getStringExtra("text"))
                        .put("at", Instant.now() - Duration.ofDays(intent.getIntExtra("ago", 0).toLong()))
                        .toString(),
                )
            }
        }
        answer(context) { "falso=${context.usesFakeGoogle()}\n${classroom.state.first()}\n${notebook.state.first()}" }
    }
}
