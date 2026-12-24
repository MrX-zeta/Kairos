package com.luis.kairos.core.notebook

import com.luis.kairos.core.google.GoogleResult

class FakeNotebookClient : NotebookClient {
    var notebooks: GoogleResult<List<Notebook>> = GoogleResult.Success(emptyList())
    val read = mutableListOf<String>()
    val revoked = mutableListOf<String>()

    override suspend fun notebooks(token: String) = notebooks.also { read += token }
    override suspend fun revoke(token: String) = GoogleResult.Success(Unit).also { revoked += token }
}
