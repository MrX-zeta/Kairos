package com.luis.kairos.core.notebook

import com.luis.kairos.core.google.GoogleHttp
import com.luis.kairos.core.google.GoogleResult
import com.luis.kairos.core.google.encoded
import com.luis.kairos.core.google.items

/** [id] es el nombre completo que da Google, como `notebooks/550e…`. */
data class Notebook(val id: String, val name: String)

/** Lo que Kairos hace en Gemini Notebook. */
interface NotebookClient {
    /** Los cuadernos propios. */
    suspend fun notebooks(token: String): GoogleResult<List<Notebook>>

    /** Quita el permiso de Kairos en la cuenta. */
    suspend fun revoke(token: String): GoogleResult<Unit>
}

val NOTEBOOK_SCOPES = listOf("https://www.googleapis.com/auth/notebook")

private const val API = "https://notebook.googleapis.com/v1/"

/** Todas las rutas de la API, que está en vista previa: si algo cambia, se corrige aquí. */
class HttpNotebookClient(private val http: GoogleHttp = GoogleHttp()) : NotebookClient {
    override suspend fun notebooks(token: String): GoogleResult<List<Notebook>> =
        http.pages("${API}notebooks?pageSize=100&filter=${"notebook.is_owner = true".encoded()}", token) { json ->
            json.items("notebooks") {
                Notebook(it.optString("name"), it.optString("displayName")).takeIf { notebook -> notebook.id.isNotEmpty() }
            }
        }

    override suspend fun revoke(token: String): GoogleResult<Unit> = http.revoke(token)
}
