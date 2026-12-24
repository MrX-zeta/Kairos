package com.luis.kairos.feature.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.luis.kairos.R
import com.luis.kairos.core.designsystem.KairosButton
import com.luis.kairos.core.designsystem.KairosSubscreenHeader
import com.luis.kairos.core.designsystem.KairosSwitchRow
import com.luis.kairos.core.designsystem.KairosTheme
import com.luis.kairos.core.google.GoogleState
import com.luis.kairos.core.google.GoogleStatus
import java.time.Instant

@Composable
fun NotebookScreen(viewModel: NotebookViewModel, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val connect = rememberGoogleSignIn(state?.consent, viewModel::picker, viewModel::onConsentOpened, viewModel::connect, viewModel::onConsentAnswered)
    state?.let {
        NotebookScreen(
            it,
            onConnect = { connect(it.notebook.account) },
            onDisconnect = viewModel::disconnect,
            onWifiOnly = viewModel::setWifiOnly,
            onBack = onBack,
            modifier,
        )
    }
}

@Composable
internal fun NotebookScreen(
    state: NotebookUiState,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
    onWifiOnly: (Boolean) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val connect = action(state.busy, NotebookWork.CONNECT, onConnect)
    val disconnect = action(state.busy, NotebookWork.DISCONNECT, onDisconnect)
    val notice = state.notice?.shown()
    Column(modifier.fillMaxSize()) {
        KairosSubscreenHeader(stringResource(R.string.notebook), onBack, back = true)
        when (state.notebook.status) {
            GoogleStatus.CONNECTED -> Body(
                notice,
                content = {
                    Intro(R.drawable.ic_check, R.string.classroom_connected)
                    Card(RowsPadding) {
                        KairosSwitchRow(
                            stringResource(R.string.notebook_wifi_only),
                            state.notebook.wifiOnly,
                            onWifiOnly,
                            icon = R.drawable.ic_sync,
                        )
                    }
                    Expiry(state.notebook.expiresAt, connect)
                },
            ) {
                SecondButton(R.string.classroom_disconnect, disconnect)
            }
            GoogleStatus.RECONNECT -> Body(
                notice,
                content = { Intro(R.drawable.ic_clock, R.string.classroom_again_title, R.string.notebook_again_text) },
            ) {
                MainButton(R.string.classroom_reconnect, connect)
                SecondButton(R.string.classroom_disconnect, disconnect)
            }
            // Los cuadernos nunca quedan bloqueados: si la cuenta no sirve, no se conecta.
            GoogleStatus.DISCONNECTED, GoogleStatus.BLOCKED -> Body(
                notice,
                content = {
                    Intro(R.drawable.ic_cap, R.string.notebook_connect_title, R.string.notebook_connect_text)
                    Card(RowsPadding) {
                        TextRow(R.drawable.ic_book, R.string.notebook_does_notebooks)
                        Line()
                        TextRow(R.drawable.ic_camera, R.string.notebook_does_photos)
                    }
                },
            ) {
                MainButton(R.string.classroom_connect, connect)
                KairosButton(stringResource(R.string.notebook_skip), onBack, secondary = true)
            }
        }
    }
}

@Composable
private fun NotebookNotice.shown() = Notice(
    stringResource(
        when (cause) {
            NotebookNotice.Cause.OFFLINE -> R.string.classroom_offline
            NotebookNotice.Cause.NOT_AVAILABLE -> R.string.notebook_not_available
            NotebookNotice.Cause.INCOMPLETE -> R.string.notebook_incomplete
            NotebookNotice.Cause.FAILED -> R.string.classroom_failed
            NotebookNotice.Cause.ACCESS_LEFT -> R.string.classroom_access_left
            NotebookNotice.Cause.SCHOOL_ACCOUNT -> R.string.notebook_school_account
            NotebookNotice.Cause.NEVER_OPENED -> R.string.notebook_never_opened
            NotebookNotice.Cause.API_OFF -> R.string.notebook_api_off
            NotebookNotice.Cause.REFUSED -> R.string.notebook_refused
        },
        code,
    ),
)

@Composable
private fun PreviewOf(status: GoogleStatus, notice: NotebookNotice? = null) = KairosTheme {
    NotebookScreen(
        NotebookUiState(GoogleState(status, authorizedAt = Instant.now()), notice = notice),
        {}, {}, {}, {},
    )
}

@Preview(widthDp = 412, heightDp = 917)
@Composable
private fun ConnectPreview() = PreviewOf(GoogleStatus.DISCONNECTED, NotebookNotice(NotebookNotice.Cause.SCHOOL_ACCOUNT, "403"))

@Preview(widthDp = 412, heightDp = 917)
@Composable
private fun ConnectedPreview() = PreviewOf(GoogleStatus.CONNECTED)
