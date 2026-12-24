package com.luis.kairos.feature.settings

import android.app.PendingIntent
import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.luis.kairos.core.google.AuthResult
import com.luis.kairos.core.google.GoogleResult
import com.luis.kairos.core.google.GoogleState
import com.luis.kairos.core.notebook.NotebookConnection
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Por qué no se pudo. [code] es lo que respondió Google, sin datos de la cuenta. */
data class NotebookNotice(val cause: Cause, val code: String = "") {
    enum class Cause { OFFLINE, NOT_AVAILABLE, INCOMPLETE, FAILED, ACCESS_LEFT, SCHOOL_ACCOUNT, NEVER_OPENED, API_OFF, REFUSED }
}

enum class NotebookWork { CONNECT, DISCONNECT }

data class NotebookUiState(
    val notebook: GoogleState = GoogleState(),
    val busy: NotebookWork? = null,
    val notice: NotebookNotice? = null,
    /** La pantalla de Google que falta abrir. */
    val consent: PendingIntent? = null,
)

internal fun GoogleResult.Failure.toNotice(): NotebookNotice = when (this) {
    GoogleResult.Offline -> NotebookNotice(NotebookNotice.Cause.OFFLINE)
    GoogleResult.Unauthorized -> NotebookNotice(NotebookNotice.Cause.REFUSED, "401")
    is GoogleResult.Forbidden -> NotebookNotice(
        when (reason) {
            "SERVICE_DISABLED" -> NotebookNotice.Cause.API_OFF
            "WORKSPACE_ACCOUNT_NOT_SUPPORTED", "PERMISSION_DENIED", "" -> NotebookNotice.Cause.SCHOOL_ACCOUNT
            else -> NotebookNotice.Cause.REFUSED
        },
        "403 $reason".trim(),
    )
    is GoogleResult.Unavailable -> NotebookNotice(
        if (code == 404) NotebookNotice.Cause.NEVER_OPENED else NotebookNotice.Cause.REFUSED,
        "$code $reason".trim(),
    )
}

class NotebookViewModel(private val connection: NotebookConnection) : ViewModel() {
    private val progress = MutableStateFlow(NotebookUiState())

    /** Nulo hasta leer lo guardado: no se ve «Conectar» con la cuenta ya conectada. */
    val uiState: StateFlow<NotebookUiState?> = combine(connection.state, progress) { notebook, progress -> progress.copy(notebook = notebook) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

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
