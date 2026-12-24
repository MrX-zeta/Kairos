package com.luis.kairos.feature.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import com.luis.kairos.core.classroom.ClassroomState
import com.luis.kairos.core.classroom.ClassroomStatus
import com.luis.kairos.core.data.longDate
import com.luis.kairos.core.designsystem.KairosButton
import com.luis.kairos.core.designsystem.KairosSubscreenHeader
import com.luis.kairos.core.designsystem.KairosSwitchRow
import com.luis.kairos.core.designsystem.KairosTheme
import com.luis.kairos.core.designsystem.elevated
import com.luis.kairos.core.designsystem.primaryText
import com.luis.kairos.core.designsystem.tertiaryText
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
    val google = rememberLauncherForActivityResult(StartIntentSenderForResult()) { viewModel.onConsentAnswered(it.data) }
    val consent = state?.consent
    LaunchedEffect(consent) {
        if (consent != null) {
            viewModel.onConsentOpened()
            google.launch(IntentSenderRequest.Builder(consent).build())
        }
    }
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
            onConnect = viewModel::connect,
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
    val connect = action(state, ClassroomWork.CONNECT, onConnect)
    val sync = action(state, ClassroomWork.SYNC, onSync)
    val disconnect = action(state, ClassroomWork.DISCONNECT, onDisconnect)
    Column(modifier.fillMaxSize()) {
        KairosSubscreenHeader(stringResource(R.string.classroom), onBack, back = true)
        when (state.classroom.status) {
            ClassroomStatus.DISCONNECTED -> Body(
                state.notice,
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
            ClassroomStatus.CONNECTED -> Body(
                state.notice,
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
            ClassroomStatus.RECONNECT -> Body(
                state.notice,
                content = { Intro(R.drawable.ic_clock, R.string.classroom_again_title, R.string.classroom_again_text) },
            ) {
                MainButton(R.string.classroom_reconnect, connect)
                SecondButton(R.string.classroom_disconnect, disconnect)
            }
            ClassroomStatus.BLOCKED -> Body(
                state.notice,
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

/** El contenido arriba y los botones abajo. Si no caben, todo se desplaza junto. */
@Composable
private fun Body(notice: ClassroomNotice?, content: @Composable ColumnScope.() -> Unit, buttons: @Composable ColumnScope.() -> Unit) {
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
                if (notice != null) Notice(notice)
                buttons()
            }
        }
    }
}

@Composable
private fun Intro(@DrawableRes icon: Int, @StringRes title: Int, @StringRes text: Int? = null, tint: Color = KairosTheme.colors.primaryText) {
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
            style = type.title.copy(fontSize = 24.sp, lineHeight = 30.sp),
        )
        if (text != null) Text(stringResource(text), color = colors.onSurfaceVariant, style = type.body)
    }
}

@Composable
private fun TextRow(@DrawableRes icon: Int, @StringRes text: Int) = Row(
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
private fun Expiry(expiresAt: Instant?, reconnect: Action) {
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
private class Action(val working: Boolean, val ready: Boolean, val run: () -> Unit)

private fun action(state: ClassroomUiState, work: ClassroomWork, run: () -> Unit) =
    Action(state.busy == work, state.busy == null) { if (state.busy == null) run() }

@Composable
private fun MainButton(@StringRes text: Int, action: Action) =
    KairosButton(stringResource(text), action.run, ready = action.ready, working = action.working)

@Composable
private fun SecondButton(@StringRes text: Int, action: Action) =
    KairosButton(stringResource(text), action.run, secondary = true, working = action.working)

@Composable
private fun Notice(notice: ClassroomNotice) = Row(
    Modifier
        .fillMaxWidth()
        .semantics { liveRegion = LiveRegionMode.Polite }
        .padding(8.dp),
    horizontalArrangement = Arrangement.spacedBy(12.dp),
) {
    val colors = KairosTheme.colors
    val good = notice == ClassroomNotice.NOTHING_NEW || notice == ClassroomNotice.FOUND
    Icon(
        painterResource(if (good) R.drawable.ic_check else R.drawable.ic_alert),
        contentDescription = null,
        Modifier.size(20.dp),
        tint = if (good) colors.primary else colors.tertiary,
    )
    Text(
        stringResource(
            when (notice) {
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
        color = colors.onSurface,
        style = KairosTheme.type.support,
    )
}

@Composable
private fun PreviewOf(status: ClassroomStatus, notice: ClassroomNotice? = null) = KairosTheme {
    ClassroomScreen(
        ClassroomUiState(ClassroomState(status, authorizedAt = Instant.now()), notice = notice),
        {}, {}, {}, {}, {}, {}, {},
    )
}

@Preview(widthDp = 412, heightDp = 917)
@Composable
private fun ConnectPreview() = PreviewOf(ClassroomStatus.DISCONNECTED, ClassroomNotice.OFFLINE)

@Preview(widthDp = 412, heightDp = 917)
@Composable
private fun ConnectedPreview() = PreviewOf(ClassroomStatus.CONNECTED)

@Preview(widthDp = 412, heightDp = 917)
@Composable
private fun ReconnectPreview() = PreviewOf(ClassroomStatus.RECONNECT)

@Preview(widthDp = 412, heightDp = 917)
@Composable
private fun BlockedPreview() = PreviewOf(ClassroomStatus.BLOCKED)
