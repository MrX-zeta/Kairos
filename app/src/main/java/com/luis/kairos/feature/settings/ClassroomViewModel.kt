package com.luis.kairos.feature.settings

import android.app.PendingIntent
import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.luis.kairos.core.classroom.ClassroomConnection
import com.luis.kairos.core.classroom.ClassroomSync
import com.luis.kairos.core.google.AuthResult
import com.luis.kairos.core.google.GoogleResult
import com.luis.kairos.core.google.GoogleState
import com.luis.kairos.core.google.GoogleStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Lo que hay que explicar del último intento. Se va con el siguiente. */
enum class ClassroomNotice { OFFLINE, NOT_AVAILABLE, INCOMPLETE, FAILED, ACCESS_LEFT, DOWN, NOTHING_NEW, FOUND }

enum class ClassroomWork { CONNECT, SYNC, DISCONNECT }

data class ClassroomUiState(
    val classroom: GoogleState = GoogleState(),
    val busy: ClassroomWork? = null,
    val notice: ClassroomNotice? = null,
    /** Lo que dejó [notice]. */
    val noticeFrom: ClassroomWork? = null,
    /** La pantalla de Google que falta abrir. */
    val consent: PendingIntent? = null,
    /** Se acaba de conectar: toca elegir las materias. */
    val choose: Boolean = false,
)

/** Lo que dijo una búsqueda ya no vale si la cuenta se bloqueó o se desconectó después. */
internal fun classroomUiState(classroom: GoogleState, progress: ClassroomUiState) = progress.copy(
    classroom = classroom,
    notice = progress.notice.takeUnless { progress.noticeFrom == ClassroomWork.SYNC && classroom.status != GoogleStatus.CONNECTED },
)

class ClassroomViewModel(private val connection: ClassroomConnection, private val sync: ClassroomSync) : ViewModel() {
    private val progress = MutableStateFlow(ClassroomUiState())

    /** Nulo hasta leer lo guardado: no se ve «Conectar» con la cuenta ya conectada. */
    val uiState: StateFlow<ClassroomUiState?> = combine(connection.state, progress, ::classroomUiState)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun picker(): Intent = connection.picker()

    /** También reconecta. */
    fun connect(account: String?) = work(ClassroomWork.CONNECT) { attend { connection.connect(account) } }

    fun onConsentOpened() = progress.update { it.copy(consent = null) }

    fun onConsentAnswered(data: Intent?, account: String?) = work(ClassroomWork.CONNECT) { attend { connection.finish(data, account) } }

    fun onChooseOpened() = progress.update { it.copy(choose = false) }

    fun sync() = work(ClassroomWork.SYNC) {
        when (val result = sync.sync(byHand = true)) {
            is GoogleResult.Success -> if (result.value > 0) ClassroomNotice.FOUND else ClassroomNotice.NOTHING_NEW
            GoogleResult.Offline -> ClassroomNotice.OFFLINE
            is GoogleResult.Unavailable -> ClassroomNotice.DOWN
            // La pantalla ya cambió y lo explica.
            GoogleResult.Unauthorized, is GoogleResult.Forbidden -> null
        }
    }

    fun disconnect() = work(ClassroomWork.DISCONNECT) { if (connection.disconnect()) null else ClassroomNotice.ACCESS_LEFT }

    fun setDetectExams(on: Boolean) {
        viewModelScope.launch { connection.setDetectExams(on) }
    }

    private suspend fun attend(attempt: suspend () -> AuthResult): ClassroomNotice? {
        val before = connection.state.first().status
        when (val result = attempt()) {
            is AuthResult.NeedsConsent -> progress.update { it.copy(consent = result.screen) }
            is AuthResult.Granted -> {
                val connected = connection.state.first().status == GoogleStatus.CONNECTED
                // Al reconectar ya estaban elegidas.
                if (connected && before != GoogleStatus.RECONNECT) progress.update { it.copy(choose = true) }
            }
            AuthResult.Cancelled -> Unit
            AuthResult.Incomplete -> return ClassroomNotice.INCOMPLETE
            AuthResult.Offline -> return ClassroomNotice.OFFLINE
            AuthResult.NotAvailable -> return ClassroomNotice.NOT_AVAILABLE
            is AuthResult.Refused, AuthResult.Failed -> return ClassroomNotice.FAILED
        }
        return null
    }

    private fun work(kind: ClassroomWork, action: suspend () -> ClassroomNotice?) {
        if (progress.value.busy != null) return
        progress.update { it.copy(busy = kind, notice = null) }
        viewModelScope.launch {
            val notice = action()
            progress.update { it.copy(busy = null, notice = notice, noticeFrom = kind) }
        }
    }
}
