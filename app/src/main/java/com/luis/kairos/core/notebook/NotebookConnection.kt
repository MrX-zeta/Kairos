package com.luis.kairos.core.notebook

import com.luis.kairos.core.google.GoogleAuth
import com.luis.kairos.core.google.GoogleConnection
import com.luis.kairos.core.google.GoogleResult
import com.luis.kairos.core.google.GoogleStatus
import com.luis.kairos.core.google.GoogleStore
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

    suspend fun setWifiOnly(on: Boolean) = store.update { it.copy(wifiOnly = on) }
}
