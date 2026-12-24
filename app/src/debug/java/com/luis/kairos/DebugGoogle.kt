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
import com.luis.kairos.core.notebook.Source
import com.luis.kairos.core.notebook.SourceState
import com.luis.kairos.core.reminders.GoogleUse
import java.io.File
import java.time.Duration
import java.time.Instant
import java.util.UUID
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import org.json.JSONObject

private const val FAKE = "fake"
private const val MODE = "mode:"
private const val GRANTED = "granted:"
private const val ANNOUNCEMENT = "announcement:"
private const val NOTEBOOK = "notebook:"
private const val SOURCE = "source:"
private const val ANSWER = "answer"
private const val GRANT = "grant"
private const val SEND_STEPS = 10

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

    override suspend fun create(token: String, name: String): GoogleResult<Notebook> = answer {
        Notebook("notebooks/${UUID.randomUUID()}", name).also { prefs.edit { putString("$NOTEBOOK${it.id}", name) } }
    }

    override suspend fun sources(token: String, notebookId: String): GoogleResult<List<Source>> = when (val answer = answer { read(notebookId) }) {
        is GoogleResult.Success -> answer.value?.let { GoogleResult.Success(it) } ?: GoogleResult.Unavailable(404, "NOT_FOUND")
        is GoogleResult.Failure -> answer
    }

    override suspend fun addText(token: String, notebookId: String, name: String, text: String): GoogleResult<Source> =
        answer { add(notebookId, name) }

    // El enlace lleva todo lo que hace falta para terminar.
    override suspend fun startUpload(token: String, notebookId: String, name: String, type: String, size: Long): GoogleResult<String> =
        answer { "$notebookId|$name" }

    override suspend fun received(link: String): GoogleResult<Long> = answer { 0L }

    override suspend fun send(link: String, file: File, from: Long, onSent: (Long) -> Unit): GoogleResult<Source> {
        repeat(SEND_STEPS) {
            delay(150)
            onSent(from + (file.length() - from) * (it + 1) / SEND_STEPS)
        }
        val answer = answer { add(link.substringBefore('|'), link.substringAfter('|')) }
        // Llegó, pero la respuesta no.
        return if (mode == "cut") GoogleResult.Offline else answer
    }

    /** Las del cuaderno, o nulo si ya no está. Tardan unos segundos en leerse. */
    private fun read(notebookId: String): List<Source>? {
        if ("$NOTEBOOK$notebookId" !in prefs) return null
        return prefs.all.filterKeys { it.startsWith("$SOURCE$notebookId:") }.map { (key, value) ->
            val saved = JSONObject(value as String)
            val state = when {
                Instant.parse(saved.getString("at")) + Duration.ofSeconds(8) > Instant.now() -> SourceState.PROCESSING
                saved.optBoolean("broken") -> SourceState.FAILED
                else -> SourceState.READY
            }
            Source(key, saved.getString("name"), state, if (state == SourceState.FAILED) 3 else null)
        }
    }

    private fun add(notebookId: String, name: String): Source {
        val id = "$SOURCE$notebookId:${UUID.randomUUID()}"
        val saved = JSONObject().put("name", name).put("at", Instant.now()).put("broken", mode == "broken")
        prefs.edit { putString(id, saved.toString()) }
        return Source(id, name, SourceState.PROCESSING)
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
 * `slow`, y `use`: `CLASSROOM`, si no se dice, o `NOTEBOOK`, que también admite `broken`, para que no pueda leer lo que
 * reciba, y `cut`, para que lo reciba sin contestar), `announce` (con `course`, `id`, `text` y `ago`, en días), `fill`
 * (con `count`: llena los cuadernos hasta ahí), `remove` (con `count`: quita las últimas), `forget`, que los borra, o `revoke`, como si se quitara desde Google.
 * Sin nada, dice cómo está todo.
 */
class DebugGoogleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val prefs = context.googlePrefs()
        prefs.edit(commit = true) {
            when (intent.getStringExtra("do")) {
                "on" -> putBoolean(FAKE, true)
                "off" -> clear()
                "mode" -> putString("$MODE${intent.getStringExtra("use") ?: GoogleUse.CLASSROOM}", intent.getStringExtra("mode"))
                "forget" -> prefs.all.keys.filter { it.startsWith(NOTEBOOK) }.forEach(::remove)
                "fill" -> prefs.all.keys.filter { it.startsWith(NOTEBOOK) }.map { it.substringAfter(NOTEBOOK) }.forEach { notebook ->
                    val before = prefs.all.keys.count { it.startsWith("$SOURCE$notebook:") }
                    (before until intent.getIntExtra("count", 0)).forEach {
                        putString("$SOURCE$notebook:$it", JSONObject().put("name", "Relleno $it").put("at", Instant.EPOCH).toString())
                    }
                }
                "remove" -> prefs.all.entries.filter { it.key.startsWith(SOURCE) }
                    .sortedByDescending { Instant.parse(JSONObject("${it.value}").getString("at")) }
                    .take(intent.getIntExtra("count", 1))
                    .forEach { remove(it.key) }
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
        val notebooks = prefs.all.filterKeys { it.startsWith(NOTEBOOK) }.map { (key, name) ->
            val sources = prefs.all.filterKeys { it.startsWith("$SOURCE${key.substringAfter(NOTEBOOK)}:") }.values
            "$name: ${sources.map { JSONObject("$it").getString("name") }.sorted()}"
        }
        answer(context) { "falso=${context.usesFakeGoogle()}\n${classroom.state.first()}\n${notebook.state.first()}\n${notebooks.joinToString("\n")}" }
    }
}
