package com.luis.kairos.core.notebook

import com.luis.kairos.core.google.GoogleAuth
import com.luis.kairos.core.google.GoogleConnection
import com.luis.kairos.core.google.GoogleResult
import com.luis.kairos.core.google.GoogleStatus
import com.luis.kairos.core.google.GoogleStore
import java.io.File
import java.time.Clock

/** La cuenta personal, donde viven los cuadernos. */
class NotebookConnection(
    auth: GoogleAuth,
    private val client: NotebookClient,
    store: GoogleStore,
    clock: Clock,
    isShared: suspend (account: String?) -> Boolean = { false },
    onLost: () -> Unit,
) : GoogleConnection(auth, store, clock, isShared, onLost) {
    override suspend fun firstRead(token: String) = client.notebooks(token)

    // La escolar o una que nunca abrió Gemini Notebook no sirven: mejor decirlo ahora que al subir.
    override fun statusAfter(read: GoogleResult<*>) = if (read is GoogleResult.Success) GoogleStatus.CONNECTED else null

    override suspend fun revoke(token: String) = client.revoke(token)

    suspend fun notebooks() = withToken(client::notebooks)

    suspend fun create(name: String) = withToken { client.create(it, name) }

    suspend fun sources(notebookId: String) = withToken { client.sources(it, notebookId) }

    suspend fun addText(notebookId: String, name: String, text: String) = withToken { client.addText(it, notebookId, name, text) }

    suspend fun startUpload(notebookId: String, name: String, type: String, size: Long) =
        withToken { client.startUpload(it, notebookId, name, type, size) }

    // Sin token y sin esperar turno: un archivo grande no debe impedir desconectar la cuenta.
    suspend fun received(link: String) = client.received(link)

    suspend fun send(link: String, file: File, from: Long, onSent: (Long) -> Unit) = client.send(link, file, from, onSent)

    suspend fun setWifiOnly(on: Boolean) = store.update { it.copy(wifiOnly = on) }
}
