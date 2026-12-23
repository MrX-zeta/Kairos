package com.luis.kairos.feature.settings

import android.app.PendingIntent
import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.luis.kairos.core.classroom.AuthResult
import com.luis.kairos.core.classroom.ClassroomConnection
import com.luis.kairos.core.classroom.ClassroomState
import com.luis.kairos.core.classroom.ClassroomStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Lo que hay que explicar del último intento. Se va con el siguiente. */
enum class ClassroomNotice { OFFLINE, NOT_AVAILABLE, INCOMPLETE, FAILED, ACCESS_LEFT }

data class ClassroomUiState(
    val classroom: ClassroomState = ClassroomState(),
    val busy: Boolean = false,
    val notice: ClassroomNotice? = null,
    /** La pantalla de Google que falta abrir. */
    val consent: PendingIntent? = null,
    /** Se acaba de conectar: toca elegir las materias. */
    val choose: Boolean = false,
)

class ClassroomViewModel(private val connection: ClassroomConnection) : ViewModel() {
    private val progress = MutableStateFlow(ClassroomUiState())

    /** Nulo hasta leer lo guardado: no se ve «Conectar» con la cuenta ya conectada. */
    val uiState: StateFlow<ClassroomUiState?> = combine(connection.state, progress) { classroom, progress ->
        progress.copy(classroom = classroom)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** También reconecta. */
    fun connect() = work { attend { connection.connect() } }

    fun onConsentOpened() = progress.update { it.copy(consent = null) }

    fun onConsentAnswered(data: Intent?) = work { attend { connection.finish(data) } }

    fun onChooseOpened() = progress.update { it.copy(choose = false) }

    fun disconnect() = work { if (connection.disconnect()) null else ClassroomNotice.ACCESS_LEFT }

    fun setDetectExams(on: Boolean) {
        viewModelScope.launch { connection.setDetectExams(on) }
    }

    private suspend fun attend(attempt: suspend () -> AuthResult): ClassroomNotice? {
        val before = connection.state.first().status
        when (val result = attempt()) {
            is AuthResult.NeedsConsent -> progress.update { it.copy(consent = result.screen) }
            is AuthResult.Granted -> {
                val connected = connection.state.first().status == ClassroomStatus.CONNECTED
                // Al reconectar ya estaban elegidas.
                if (connected && before != ClassroomStatus.RECONNECT) progress.update { it.copy(choose = true) }
            }
            AuthResult.Cancelled -> Unit
            AuthResult.Incomplete -> return ClassroomNotice.INCOMPLETE
            AuthResult.Offline -> return ClassroomNotice.OFFLINE
            AuthResult.NotAvailable -> return ClassroomNotice.NOT_AVAILABLE
            AuthResult.Failed -> return ClassroomNotice.FAILED
        }
        return null
    }

    private fun work(action: suspend () -> ClassroomNotice?) {
        if (progress.value.busy) return
        progress.update { it.copy(busy = true, notice = null) }
        viewModelScope.launch {
            val notice = action()
            progress.update { it.copy(busy = false, notice = notice) }
        }
    }
}
