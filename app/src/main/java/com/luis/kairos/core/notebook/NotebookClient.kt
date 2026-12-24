package com.luis.kairos.core.notebook

import com.luis.kairos.core.google.GoogleHttp
import com.luis.kairos.core.google.GoogleResult
import com.luis.kairos.core.google.encoded
import com.luis.kairos.core.google.items
import com.luis.kairos.core.google.jsonHeaders
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import org.json.JSONException
import org.json.JSONObject

/** [id] es el nombre completo que da Google, como `notebooks/550e…`. */
data class Notebook(val id: String, val name: String)

/** Un apunte o unas instrucciones dentro de un cuaderno. [error] es el código de Google si no lo pudo leer. */
data class Source(val id: String, val name: String, val state: SourceState, val error: Int? = null)

enum class SourceState { PROCESSING, READY, FAILED }

/** Lo que Kairos hace en Gemini Notebook. La API no deja borrar nada. */
interface NotebookClient {
    /** Los cuadernos propios. */
    suspend fun notebooks(token: String): GoogleResult<List<Notebook>>

    suspend fun create(token: String, name: String): GoogleResult<Notebook>

    suspend fun sources(token: String, notebookId: String): GoogleResult<List<Source>>

    /** Un texto en Markdown. */
    suspend fun addText(token: String, notebookId: String, name: String, text: String): GoogleResult<Source>

    /** Devuelve la dirección para mandar el archivo, que ya no necesita el token. */
    suspend fun startUpload(token: String, notebookId: String, name: String, type: String, size: Long): GoogleResult<String>

    /** Cuántos bytes tiene ya Google de un envío que se cortó. */
    suspend fun received(link: String): GoogleResult<Long>

    /** Manda lo que falta del archivo, desde [from], y lo da por terminado. [onSent] recibe cuántos bytes van. */
    suspend fun send(link: String, file: File, from: Long, onSent: (Long) -> Unit): GoogleResult<Source>

    /** Quita el permiso de Kairos en la cuenta. */
    suspend fun revoke(token: String): GoogleResult<Unit>
}

val NOTEBOOK_SCOPES = listOf("https://www.googleapis.com/auth/notebook")

/** Donde se abre un cuaderno en el navegador o en su app. Sin [id], la lista de todos. */
fun notebookUrl(id: String?) = "https://notebook.google.com/" + id?.let { "notebook/" + it.removePrefix("notebooks/") }.orEmpty()

private const val HOST = "https://notebook.googleapis.com/"
private const val API = "${HOST}v1/"

/** Lo que Android deja correr a un trabajo en segundo plano. Lo que falte sigue en el siguiente. */
private const val SEND_LIMIT_MS = 10 * 60 * 1000L

/** Va dentro de direcciones: con otra forma no se usa. */
private val NOTEBOOK_ID = Regex("notebooks/[\\w-]+")

/** Todas las rutas de la API, que está en vista previa: si algo cambia, se corrige aquí. */
class HttpNotebookClient(private val http: GoogleHttp = GoogleHttp()) : NotebookClient {
    override suspend fun notebooks(token: String): GoogleResult<List<Notebook>> =
        http.pages("${API}notebooks?pageSize=100&filter=${"notebook.is_owner = true".encoded()}", token) { json ->
            json.items("notebooks") { it.toNotebook() }
        }

    override suspend fun create(token: String, name: String): GoogleResult<Notebook> =
        http.post("${API}notebooks", token, JSONObject().put("display_name", name)) { it.toNotebook() ?: throw JSONException("sin id") }

    override suspend fun sources(token: String, notebookId: String): GoogleResult<List<Source>> =
        http.pages("$API$notebookId/sources?pageSize=100", token) { json -> json.items("sources") { it.toSource() } }

    override suspend fun addText(token: String, notebookId: String, name: String, text: String): GoogleResult<Source> {
        val body = JSONObject()
            .put("display_name", name)
            .put("mime_type", "text/markdown")
            .put("text_content", JSONObject().put("content", text))
        return http.post("$API$notebookId/sources", token, body) { it.toSource() ?: throw JSONException("sin id") }
    }

    override suspend fun startUpload(token: String, notebookId: String, name: String, type: String, size: Long): GoogleResult<String> {
        val headers = jsonHeaders(token) + mapOf(
            "X-Goog-Upload-Protocol" to "resumable",
            "X-Goog-Upload-Command" to "start",
            "X-Goog-Upload-Header-Content-Length" to "$size",
            "X-Goog-Upload-Header-Content-Type" to type,
        )
        val body = JSONObject().put("source", JSONObject().put("displayName", name))
        return http.post("${HOST}upload/v1/$notebookId/sources:upload", headers, body.toString().toByteArray()) { connection, _ ->
            connection.getHeaderField("X-Goog-Upload-URL")?.takeIf(::isGoogle) ?: throw JSONException("sin dirección")
        }
    }

    override suspend fun received(link: String): GoogleResult<Long> =
        http.post(link, mapOf("X-Goog-Upload-Command" to "query"), ByteArray(0)) { connection, _ ->
            connection.received() ?: throw JSONException("ya no está abierto")
        }

    override suspend fun send(link: String, file: File, from: Long, onSent: (Long) -> Unit): GoogleResult<Source> {
        val headers = mapOf(
            "X-Goog-Upload-Command" to "upload, finalize",
            "X-Goog-Upload-Offset" to "$from",
            "Content-Type" to "application/octet-stream",
        )
        return http.post(link, headers, file, from, SEND_LIMIT_MS, onSent) { _, body ->
            JSONObject(body).optJSONObject("source")?.toSource() ?: throw JSONException("sin fuente")
        }
    }

    override suspend fun revoke(token: String): GoogleResult<Unit> = http.revoke(token)
}

/** Los apuntes solo se mandan a Google. */
private fun isGoogle(link: String): Boolean = link.startsWith("https://") && URL(link).host.endsWith(".googleapis.com")

private fun HttpURLConnection.received(): Long? =
    getHeaderField("X-Goog-Upload-Size-Received")?.toLongOrNull()?.takeIf { getHeaderField("X-Goog-Upload-Status") == "active" }

private fun JSONObject.toNotebook() = Notebook(optString("name"), optString("displayName")).takeIf { NOTEBOOK_ID.matches(it.id) }

/** Nula si se está borrando. */
private fun JSONObject.toSource(): Source? {
    val state = when (optString("state")) {
        "ACTIVE" -> SourceState.READY
        "FAILED" -> SourceState.FAILED
        "DELETING" -> return null
        else -> SourceState.PROCESSING
    }
    return Source(optString("name"), optString("displayName"), state, optJSONObject("error")?.optInt("code")).takeIf { it.id.isNotEmpty() }
}
