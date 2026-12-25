package com.luis.kairos.feature.settings

import android.app.PendingIntent
import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.luis.kairos.core.data.UploadState
import com.luis.kairos.core.google.AuthResult
import com.luis.kairos.core.google.GoogleState
import com.luis.kairos.core.notebook.NotebookConnection
import com.luis.kairos.core.notebook.NotebookNotice
import com.luis.kairos.core.notebook.toNotice
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class NotebookWork { CONNECT, DISCONNECT }

data class NotebookUiState(
    val notebook: GoogleState = GoogleState(),
    val busy: NotebookWork? = null,
    val notice: NotebookNotice? = null,
    /** Apuntes en espera y los que fallaron. */
    val waiting: Int = 0,
    val failed: Int = 0,
    val uploading: Boolean = false,
    /** La pantalla de Google que falta abrir. */
    val consent: PendingIntent? = null,
)

class NotebookViewModel(
    private val connection: NotebookConnection,
    unsent: Flow<List<UploadState>>,
    uploading: Flow<Boolean>,
    private val onRetry: suspend () -> Unit,
) : ViewModel() {
    private val progress = MutableStateFlow(NotebookUiState())

    /** Nulo hasta leer lo guardado: no se ve «Conectar» con la cuenta ya conectada. */
    val uiState: StateFlow<NotebookUiState?> = combine(connection.state, progress, unsent, uploading) { notebook, progress, unsent, uploading ->
        val failed = unsent.count { it == UploadState.FAILED }
        progress.copy(notebook = notebook, waiting = unsent.size - failed, failed = failed, uploading = uploading && unsent.size > failed)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun sendPending() {
        viewModelScope.launch { onRetry() }
    }

    fun picker(): Intent = connection.picker()

    /** También reconecta. */
    fun connect(account: String?) = work(NotebookWork.CONNECT) { attend(connection.connect(account)) }

    fun onConsentOpened() = progress.update { it.copy(consent = null) }

    fun onConsentAnswered(data: Intent?, account: String?) = work(NotebookWork.CONNECT) { attend(connection.finish(data, account)) }

    fun disconnect() = work(NotebookWork.DISCONNECT) {
        if (connection.disconnect()) null else NotebookNotice(NotebookNotice.Cause.ACCESS_LEFT)
    }

    fun setWifiOnly(on: Boolean) {
        viewModelScope.launch { connection.setWifiOnly(on) }
    }

    private fun attend(result: AuthResult): NotebookNotice? = when (result) {
        is AuthResult.NeedsConsent -> null.also { progress.update { it.copy(consent = result.screen) } }
        is AuthResult.Granted, AuthResult.Cancelled -> null
        is AuthResult.Refused -> result.cause.toNotice()
        AuthResult.Incomplete -> NotebookNotice(NotebookNotice.Cause.INCOMPLETE)
        AuthResult.Offline -> NotebookNotice(NotebookNotice.Cause.OFFLINE)
        AuthResult.NotAvailable -> NotebookNotice(NotebookNotice.Cause.NOT_AVAILABLE)
        AuthResult.Failed -> NotebookNotice(NotebookNotice.Cause.FAILED)
    }

    private fun work(kind: NotebookWork, action: suspend () -> NotebookNotice?) {
        if (progress.value.busy != null) return
        progress.update { it.copy(busy = kind, notice = null) }
        viewModelScope.launch {
            val notice = action()
            progress.update { it.copy(busy = null, notice = notice) }
        }
    }
}
