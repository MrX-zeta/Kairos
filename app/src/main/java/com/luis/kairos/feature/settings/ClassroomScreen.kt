package com.luis.kairos.feature.settings

import android.app.PendingIntent
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult
import androidx.activity.result.contract.ActivityResultContracts.StartIntentSenderForResult
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.luis.kairos.R
import com.luis.kairos.core.data.longDate
import com.luis.kairos.core.designsystem.KairosButton
import com.luis.kairos.core.designsystem.KairosSubscreenHeader
import com.luis.kairos.core.designsystem.KairosSwitchRow
import com.luis.kairos.core.designsystem.KairosTheme
import com.luis.kairos.core.designsystem.Text
import com.luis.kairos.core.designsystem.elevated
import com.luis.kairos.core.designsystem.primaryText
import com.luis.kairos.core.designsystem.tertiaryText
import com.luis.kairos.core.google.GoogleState
import com.luis.kairos.core.google.GoogleStatus
import com.luis.kairos.core.google.pickedAccount
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@Composable
fun ClassroomScreen(
    viewModel: ClassroomViewModel,
    onChooseCourses: () -> Unit,
    onAddExam: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val connect = rememberGoogleSignIn(state?.consent, viewModel::picker, viewModel::onConsentOpened, viewModel::connect, viewModel::onConsentAnswered)
    val choose = state?.choose == true
    LaunchedEffect(choose) {
        if (choose) {
            viewModel.onChooseOpened()
            onChooseCourses()
        }
    }
    state?.let {
        ClassroomScreen(
            it,
            // Si la escuela la bloqueó, quizá toca otra.
            onConnect = { connect(it.classroom.account.takeUnless { _ -> it.classroom.status == GoogleStatus.BLOCKED }) },
            onSync = viewModel::sync,
            onDisconnect = viewModel::disconnect,
            onDetectExams = viewModel::setDetectExams,
            onChooseCourses = onChooseCourses,
            onAddExam = onAddExam,
            onBack = onBack,
            modifier,
        )
    }
}

@Composable
internal fun ClassroomScreen(
    state: ClassroomUiState,
    onConnect: () -> Unit,
    onSync: () -> Unit,
    onDisconnect: () -> Unit,
    onDetectExams: (Boolean) -> Unit,
    onChooseCourses: () -> Unit,
    onAddExam: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = KairosTheme.colors
    val notice = state.notice?.shown()
    val connect = action(state.busy, ClassroomWork.CONNECT, onConnect)
    val sync = action(state.busy, ClassroomWork.SYNC, onSync)
    val disconnect = action(state.busy, ClassroomWork.DISCONNECT, onDisconnect)
    Column(modifier.fillMaxSize()) {
        KairosSubscreenHeader(stringResource(R.string.classroom), onBack, back = true)
        when (state.classroom.status) {
            GoogleStatus.DISCONNECTED -> Body(
                notice,
                content = {
                    Intro(R.drawable.ic_cap, R.string.classroom_connect_title, R.string.classroom_connect_text)
                    Card(RowsPadding) {
                        TextRow(R.drawable.ic_book, R.string.classroom_reads_subjects)
                        Line()
                        TextRow(R.drawable.ic_bell, R.string.classroom_reads_board)
                    }
                },
            ) {
                MainButton(R.string.classroom_connect, connect)
                KairosButton(stringResource(R.string.classroom_skip), onBack, secondary = true)
            }
            GoogleStatus.CONNECTED -> Body(
                notice,
                content = {
                    Intro(R.drawable.ic_check, R.string.classroom_connected)
                    Card(RowsPadding) {
                        KairosSwitchRow(
                            stringResource(R.string.classroom_detect),
                            state.classroom.detectExams,
                            onDetectExams,
                            icon = R.drawable.ic_search,
                        )
                        Line()
                        LinkRow(R.drawable.ic_book, stringResource(R.string.classroom_courses), value = null, onChooseCourses)
                    }
                    Expiry(state.classroom.expiresAt, connect)
                },
            ) {
                // Sin detectar, no hay nada que buscar.
                if (state.classroom.detectExams) MainButton(R.string.classroom_sync, sync)
                SecondButton(R.string.classroom_disconnect, disconnect)
            }
            GoogleStatus.RECONNECT -> Body(
                notice,
                content = { Intro(R.drawable.ic_clock, R.string.classroom_again_title, R.string.classroom_again_text) },
            ) {
                MainButton(R.string.classroom_reconnect, connect)
                SecondButton(R.string.classroom_disconnect, disconnect)
            }
            GoogleStatus.BLOCKED -> Body(
                notice,
                content = {
                    Intro(R.drawable.ic_alert, R.string.classroom_blocked_title, R.string.classroom_blocked_text, colors.tertiaryText)
                    Card(RowsPadding) {
                        LinkRow(R.drawable.ic_plus, stringResource(R.string.classroom_add_by_hand), value = null, onAddExam)
                    }
                },
            ) {
                SecondButton(R.string.classroom_retry, connect)
            }
        }
    }
}

/**
 * Lo que hace entrar con Google: elige la cuenta si todavía no se sabe cuál es, y abre [consent] cuando falta aceptar.
 */
@Composable
internal fun rememberGoogleSignIn(
    consent: PendingIntent?,
    picker: () -> Intent,
    onConsentOpened: () -> Unit,
    onConnect: (account: String) -> Unit,
    onConsentAnswered: (data: Intent?, account: String?) -> Unit,
): (account: String?) -> Unit {
    // Guardada: Android puede cerrar la app mientras se ve la pantalla de Google.
    var account by rememberSaveable { mutableStateOf<String?>(null) }
    val google = rememberLauncherForActivityResult(StartIntentSenderForResult()) { onConsentAnswered(it.data, account) }
    val accounts = rememberLauncherForActivityResult(StartActivityForResult()) { result ->
        result.data.pickedAccount()?.let {
            account = it
            onConnect(it)
        }
    }
    LaunchedEffect(consent) {
        if (consent != null) {
            onConsentOpened()
            google.launch(IntentSenderRequest.Builder(consent).build())
        }
    }
    return { known ->
        if (known == null) {
            accounts.launch(picker())
        } else {
            account = known
            onConnect(known)
        }
    }
}

/** El contenido arriba y los botones abajo. Si no caben, todo se desplaza junto. */
@Composable
internal fun Body(notice: Notice?, content: @Composable ColumnScope.() -> Unit, buttons: @Composable ColumnScope.() -> Unit) {
    val margin = KairosTheme.spacing.screenMargin
    BoxWithConstraints(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .heightIn(min = maxHeight)
                .padding(start = margin, top = 8.dp, end = margin, bottom = margin),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(Modifier.padding(bottom = margin), Arrangement.spacedBy(margin), content = content)
            Column(verticalArrangement = Arrangement.spacedBy(KairosTheme.spacing.betweenCards)) {
                if (notice != null) NoticeRow(notice)
                buttons()
            }
        }
    }
}

@Composable
internal fun Intro(@DrawableRes icon: Int, @StringRes title: Int, @StringRes text: Int? = null, tint: Color = KairosTheme.colors.primaryText) {
    val colors = KairosTheme.colors
    val type = KairosTheme.type
    Column(
        Modifier
            .fillMaxWidth()
            .elevated(KairosTheme.shapes.dialog, colors.surface)
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            Modifier
                .size(56.dp)
                .background(colors.surfaceContainerHigh, KairosTheme.shapes.group),
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(icon), contentDescription = null, Modifier.size(28.dp), tint = tint)
        }
        Text(
            stringResource(title),
            Modifier.semantics { heading() },
            color = colors.onSurface,
            style = type.dialogTitle.copy(fontSize = 24.sp, lineHeight = 30.sp),
        )
        if (text != null) Text(stringResource(text), color = colors.onSurfaceVariant, style = type.body)
    }
}

@Composable
internal fun TextRow(@DrawableRes icon: Int, @StringRes text: Int) = Row(
    Modifier
        .fillMaxWidth()
        .heightIn(min = 60.dp)
        .padding(vertical = 8.dp),
    horizontalArrangement = Arrangement.spacedBy(14.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    val colors = KairosTheme.colors
    Icon(painterResource(icon), contentDescription = null, Modifier.size(22.dp), tint = colors.onSurfaceVariant)
    Text(stringResource(text), color = colors.onSurface, style = KairosTheme.type.body.copy(fontWeight = FontWeight.Medium))
}

/** Cuándo toca volver a entrar, y el botón para hacerlo antes. */
@Composable
internal fun Expiry(expiresAt: Instant?, reconnect: Action) {
    val colors = KairosTheme.colors
    val date = expiresAt?.atZone(ZoneId.systemDefault())?.toLocalDate()
    Column(
        Modifier
            .fillMaxWidth()
            .elevated(KairosTheme.shapes.card, colors.surfaceContainerHigh)
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Icon(painterResource(R.drawable.ic_clock), contentDescription = null, Modifier.size(22.dp), tint = colors.primaryText)
            Text(
                if (date == null || date <= LocalDate.now()) {
                    stringResource(R.string.classroom_expiry_now)
                } else {
                    stringResource(R.string.classroom_expiry, LocalResources.current.longDate(date))
                },
                color = colors.onSurface,
                style = KairosTheme.type.support,
            )
        }
        SecondButton(R.string.classroom_reconnect, reconnect)
    }
}

/** Mientras una trabaja no responde ninguna, y solo esa lo dice. */
internal class Action(val working: Boolean, val ready: Boolean, val run: () -> Unit)

/** [busy] es lo que se está haciendo, si hay algo. */
internal fun action(busy: Any?, work: Any, run: () -> Unit) = Action(busy == work, busy == null) { if (busy == null) run() }

@Composable
internal fun MainButton(@StringRes text: Int, action: Action) =
    KairosButton(stringResource(text), action.run, ready = action.ready, working = action.working)

@Composable
internal fun SecondButton(@StringRes text: Int, action: Action) =
    KairosButton(stringResource(text), action.run, secondary = true, working = action.working)

/** Lo que hay que explicar del último intento. */
internal class Notice(val text: String, @param:DrawableRes val icon: Int = R.drawable.ic_alert)

@Composable
private fun NoticeRow(notice: Notice) = Row(
    Modifier
        .fillMaxWidth()
        .semantics { liveRegion = LiveRegionMode.Polite }
        .padding(8.dp),
    horizontalArrangement = Arrangement.spacedBy(12.dp),
) {
    val colors = KairosTheme.colors
    Icon(
        painterResource(notice.icon),
        contentDescription = null,
        Modifier.size(20.dp),
        tint = if (notice.icon == R.drawable.ic_alert) colors.tertiary else colors.primary,
    )
    Text(notice.text, color = colors.onSurface, style = KairosTheme.type.support)
}

@Composable
private fun ClassroomNotice.shown() = Notice(
    stringResource(
        when (this) {
            ClassroomNotice.OFFLINE -> R.string.classroom_offline
            ClassroomNotice.NOT_AVAILABLE -> R.string.classroom_not_available
            ClassroomNotice.INCOMPLETE -> R.string.classroom_incomplete
            ClassroomNotice.FAILED -> R.string.classroom_failed
            ClassroomNotice.ACCESS_LEFT -> R.string.classroom_access_left
            ClassroomNotice.DOWN -> R.string.courses_down
            ClassroomNotice.NOTHING_NEW -> R.string.sync_nothing
            ClassroomNotice.FOUND -> R.string.sync_found
        },
    ),
    if (this == ClassroomNotice.NOTHING_NEW || this == ClassroomNotice.FOUND) R.drawable.ic_check else R.drawable.ic_alert,
)

@Composable
private fun PreviewOf(status: GoogleStatus, notice: ClassroomNotice? = null) = KairosTheme {
    ClassroomScreen(
        ClassroomUiState(GoogleState(status, authorizedAt = Instant.now()), notice = notice),
        {}, {}, {}, {}, {}, {}, {},
    )
}

@Preview(widthDp = 412, heightDp = 917)
@Composable
private fun ConnectPreview() = PreviewOf(GoogleStatus.DISCONNECTED, ClassroomNotice.OFFLINE)

@Preview(widthDp = 412, heightDp = 917)
@Composable
private fun ConnectedPreview() = PreviewOf(GoogleStatus.CONNECTED)

@Preview(widthDp = 412, heightDp = 917)
@Composable
private fun ReconnectPreview() = PreviewOf(GoogleStatus.RECONNECT)

@Preview(widthDp = 412, heightDp = 917)
@Composable
private fun BlockedPreview() = PreviewOf(GoogleStatus.BLOCKED)
