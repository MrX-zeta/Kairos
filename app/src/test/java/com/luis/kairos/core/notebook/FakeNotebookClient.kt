package com.luis.kairos.core.notebook

import com.luis.kairos.core.google.GoogleResult
import java.io.File

class FakeNotebookClient : NotebookClient {
    var notebooks: GoogleResult<List<Notebook>> = GoogleResult.Success(emptyList())
    val read = mutableListOf<String>()
    val revoked = mutableListOf<String>()

    override suspend fun notebooks(token: String) = notebooks.also { read += token }
    override suspend fun create(token: String, name: String) = error("no se usa")
    override suspend fun sources(token: String, notebookId: String) = error("no se usa")
    override suspend fun addText(token: String, notebookId: String, name: String, text: String) = error("no se usa")
    override suspend fun startUpload(token: String, notebookId: String, name: String, type: String, size: Long) = error("no se usa")
    override suspend fun received(link: String) = error("no se usa")
    override suspend fun send(link: String, file: File, from: Long, onSent: (Long) -> Unit) = error("no se usa")
    override suspend fun revoke(token: String) = GoogleResult.Success(Unit).also { revoked += token }
}
