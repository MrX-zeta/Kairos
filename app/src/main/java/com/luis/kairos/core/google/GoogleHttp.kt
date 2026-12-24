package com.luis.kairos.core.google

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

sealed interface GoogleResult<out T> {
    data class Success<T>(val value: T) : GoogleResult<T>

    sealed interface Failure : GoogleResult<Nothing>

    /** Google ya no acepta ese token. */
    data object Unauthorized : Failure

    /** Sin permiso para eso o para esa cuenta. [reason] es la causa que da Google, como `SERVICE_DISABLED`. */
    data class Forbidden(val reason: String = "") : Failure

    /** No hubo respuesta: casi siempre, sin internet. */
    data object Offline : Failure

    /** Google respondió otra cosa. [code] es 200 si no se entendió y 0 si falló Google Play Services. */
    data class Unavailable(val code: Int, val reason: String = "") : Failure
}

private const val REVOKE = "https://oauth2.googleapis.com/revoke"
private const val TIMEOUT_MS = 15_000
private const val MAX_RESPONSE_BYTES = 2 * 1024 * 1024

/** Nadie tiene tantas cosas: corta una respuesta que nunca termine de paginar. */
private const val MAX_PAGES = 20

/** Las causas son constantes de Google. Cualquier otra cosa podría traer datos de la cuenta. */
private val REASON = Regex("[A-Z][A-Z_]{1,60}")

/** Nada de esto se escribe en Logcat: ni el token ni lo que responde Google. */
class GoogleHttp(private val open: (URL) -> HttpURLConnection = { it.openConnection() as HttpURLConnection }) {
    suspend fun <T> get(url: String, token: String, read: (JSONObject) -> T): GoogleResult<T> =
        request(url, { it.authorize(token) }) { read(JSONObject(it)) }

    /** Todas las páginas de una lista. [url] ya trae sus propios parámetros. */
    suspend fun <T> pages(url: String, token: String, read: (JSONObject) -> List<T>): GoogleResult<List<T>> {
        val all = mutableListOf<T>()
        var page = ""
        repeat(MAX_PAGES) {
            val response = get(if (page.isEmpty()) url else "$url&pageToken=${page.encoded()}", token) { json ->
                json.optString("nextPageToken") to read(json)
            }
            val (next, found) = when (response) {
                is GoogleResult.Success -> response.value
                is GoogleResult.Failure -> return response
            }
            all += found
            if (next.isEmpty()) return GoogleResult.Success(all)
            page = next
        }
        return GoogleResult.Success(all)
    }

    /**
     * Quita el permiso de Kairos en la cuenta, para todo lo que tenga aceptado ahí.
     * En el cuerpo y no en la dirección, que puede quedar en registros ajenos.
     */
    suspend fun revoke(token: String): GoogleResult<Unit> = request(REVOKE, { connection ->
        connection.requestMethod = "POST"
        connection.doOutput = true
        connection.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
        connection.outputStream.use { it.write("token=${token.encoded()}".toByteArray()) }
    }) { }

    private suspend fun <T> request(
        url: String,
        prepare: (HttpURLConnection) -> Unit,
        read: (String) -> T,
    ): GoogleResult<T> = withContext(Dispatchers.IO) {
        val connection = open(URL(url))
        // Los límites de abajo son por cada lectura; este, para todo.
        val limit = launch {
            delay(TIMEOUT_MS.toLong())
            connection.disconnect()
        }
        try {
            connection.connectTimeout = TIMEOUT_MS
            connection.readTimeout = TIMEOUT_MS
            connection.useCaches = false
            // El token no sale hacia otra dirección.
            connection.instanceFollowRedirects = false
            prepare(connection)
            when (val code = connection.responseCode) {
                200 -> connection.inputStream.use { it.readLimited() }
                    ?.let { GoogleResult.Success(read(it)) }
                    ?: GoogleResult.Unavailable(code)
                401 -> GoogleResult.Unauthorized
                403 -> GoogleResult.Forbidden(connection.reason())
                else -> GoogleResult.Unavailable(code, connection.reason())
            }
        } catch (_: IOException) {
            GoogleResult.Offline
        } catch (_: JSONException) {
            GoogleResult.Unavailable(200)
        } finally {
            limit.cancel()
            connection.disconnect()
        }
    }
}

private fun HttpURLConnection.authorize(token: String) = setRequestProperty("Authorization", "Bearer $token")

/** La causa del error, la más precisa que traiga. Vacía si no dice o no se entiende. */
private fun HttpURLConnection.reason(): String = try {
    val error = errorStream?.use { it.readLimited() }?.let(::JSONObject)?.optJSONObject("error")
    val reasons = error?.items("details") { it.optString("reason") }.orEmpty() + error?.optString("status").orEmpty()
    reasons.firstOrNull(REASON::matches).orEmpty()
} catch (_: IOException) {
    ""
} catch (_: JSONException) {
    ""
}

internal fun String.encoded(): String = URLEncoder.encode(this, "UTF-8")

/** Nulo si pasa del límite. */
private fun InputStream.readLimited(): String? {
    val bytes = ByteArrayOutputStream()
    val buffer = ByteArray(16 * 1024)
    while (true) {
        val count = read(buffer)
        if (count < 0) return bytes.toString("UTF-8")
        if (bytes.size() + count > MAX_RESPONSE_BYTES) return null
        bytes.write(buffer, 0, count)
    }
}

/** Todo es opcional: sin la lista, vacía; un elemento con otra forma se salta. */
internal fun <T : Any> JSONObject.items(name: String, read: (JSONObject) -> T?): List<T> {
    val array = optJSONArray(name) ?: JSONArray()
    return (0 until array.length()).mapNotNull { index -> array.optJSONObject(index)?.let(read) }
}
