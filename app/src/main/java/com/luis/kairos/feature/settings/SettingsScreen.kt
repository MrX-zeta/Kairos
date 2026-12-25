package com.luis.kairos.feature.settings

import android.content.Intent
import android.provider.Settings as AndroidSettings
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.luis.kairos.R
import com.luis.kairos.core.data.Settings
import com.luis.kairos.core.designsystem.KairosSubscreenHeader
import com.luis.kairos.core.designsystem.KairosSwitchRow
import com.luis.kairos.core.designsystem.KairosTheme
import com.luis.kairos.core.designsystem.Text
import com.luis.kairos.core.designsystem.elevated
import com.luis.kairos.core.designsystem.panel
import com.luis.kairos.core.designsystem.toneIndication
import com.luis.kairos.core.google.GoogleStatus

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    classroom: GoogleStatus,
    notebook: GoogleStatus,
    onAppearance: () -> Unit,
    onLanguage: () -> Unit,
    onClassroom: () -> Unit,
    onNotebook: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val settings by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var noticesOn by remember { mutableStateOf(true) }
    // Se vuelve a mirar al regresar de los ajustes de Android.
    LifecycleResumeEffect(Unit) {
        noticesOn = NotificationManagerCompat.from(context).areNotificationsEnabled()
        onPauseOrDispose {}
    }
    SettingsScreen(settings, classroom, notebook, viewModel::update, onAppearance, onLanguage, onClassroom, onNotebook, onBack, modifier, noticesOn, onAllowNotices = {
        context.startActivity(
            Intent(AndroidSettings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(AndroidSettings.EXTRA_APP_PACKAGE, context.packageName),
        )
    })
}

internal val RowsPadding = PaddingValues(start = 18.dp, top = 4.dp, end = 16.dp, bottom = 4.dp)

@Composable
internal fun SettingsScreen(
    settings: Settings,
    classroom: GoogleStatus,
    notebook: GoogleStatus,
    onUpdate: ((Settings) -> Settings) -> Unit,
    onAppearance: () -> Unit,
    onLanguage: () -> Unit,
    onClassroom: () -> Unit,
    onNotebook: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    noticesOn: Boolean = true,
    onAllowNotices: () -> Unit = {},
) {
    val colors = KairosTheme.colors
    Subscreen(stringResource(R.string.home_settings), onBack, modifier) {
        Card(RowsPadding) {
            LinkRow(R.drawable.ic_drop, stringResource(R.string.appearance), settings.theme.fullName(), onAppearance)
            Line()
            LinkRow(R.drawable.ic_globe, stringResource(R.string.language), languageName(), onLanguage)
            Line()
            LinkRow(R.drawable.ic_cap, stringResource(R.string.classroom), stringResource(classroom.label), onClassroom)
            Line()
            LinkRow(R.drawable.ic_book, stringResource(R.string.notebook), stringResource(notebook.label), onNotebook)
        }
        Section(stringResource(R.string.settings_times)) {
            Card(PaddingValues(18.dp), arrangement = Arrangement.spacedBy(18.dp)) {
                Minutes(R.string.timer_focus, Settings.FOCUS_OPTIONS, settings.focusMinutes, colors.primary) { minutes ->
                    onUpdate { it.copy(focusMinutes = minutes) }
                }
                Minutes(R.string.timer_short_break, Settings.SHORT_BREAK_OPTIONS, settings.shortBreakMinutes, colors.secondary) { minutes ->
                    onUpdate { it.copy(shortBreakMinutes = minutes) }
                }
                Minutes(R.string.timer_long_break, Settings.LONG_BREAK_OPTIONS, settings.longBreakMinutes, colors.secondary) { minutes ->
                    onUpdate { it.copy(longBreakMinutes = minutes) }
                }
            }
        }
        Section(stringResource(R.string.settings_session)) {
            Card(RowsPadding) {
                SwitchRow(R.drawable.ic_play, R.string.settings_auto_breaks, settings.autoStartBreaks) { on ->
                    onUpdate { it.copy(autoStartBreaks = on) }
                }
                Line()
                SwitchRow(R.drawable.ic_sun, R.string.settings_screen_on, settings.keepScreenOn) { on ->
                    onUpdate { it.copy(keepScreenOn = on) }
                }
            }
        }
        Section(stringResource(R.string.settings_notices)) {
            Card(RowsPadding) {
                if (!noticesOn) {
                    LinkRow(
                        R.drawable.ic_bell,
                        stringResource(R.string.settings_notices_off),
                        stringResource(R.string.settings_notices_allow),
                        onAllowNotices,
                    )
                    Line()
                }
                SwitchRow(R.drawable.ic_clock, R.string.settings_timer_notification, settings.timerInNotification) { on ->
                    onUpdate { it.copy(timerInNotification = on) }
                }
                Line()
                SwitchRow(R.drawable.ic_bell, R.string.settings_phase_notice, settings.notifyPhaseChange) { on ->
                    onUpdate { it.copy(notifyPhaseChange = on) }
                }
                Line()
                SwitchRow(R.drawable.ic_sound, R.string.settings_sound, settings.sound) { on ->
                    onUpdate { it.copy(sound = on) }
                }
                Line()
                SwitchRow(R.drawable.ic_vibrate, R.string.settings_vibrate, settings.vibrate) { on ->
                    onUpdate { it.copy(vibrate = on) }
                }
            }
        }
        Section(stringResource(R.string.sessions_exams)) {
            Card(RowsPadding) {
                SwitchRow(R.drawable.ic_calendar, R.string.exam_remind_week, settings.examWeekNotice) { on ->
                    onUpdate { it.copy(examWeekNotice = on) }
                }
                Line()
                SwitchRow(R.drawable.ic_bell, R.string.exam_remind_day, settings.examDayNotice) { on ->
                    onUpdate { it.copy(examDayNotice = on) }
                }
            }
        }
    }
}

@get:StringRes
private val GoogleStatus.label
    get() = when (this) {
        GoogleStatus.DISCONNECTED -> R.string.classroom_status_off
        GoogleStatus.CONNECTED -> R.string.classroom_status_on
        GoogleStatus.RECONNECT -> R.string.classroom_reconnect
        GoogleStatus.BLOCKED -> R.string.classroom_status_blocked
    }

/** Encabezado con flecha y contenido que se desplaza. */
@Composable
internal fun Subscreen(title: String, onBack: () -> Unit, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val margin = KairosTheme.spacing.screenMargin
    Column(modifier.fillMaxSize()) {
        KairosSubscreenHeader(title, onBack, back = true)
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(start = margin, top = 8.dp, end = margin, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(KairosTheme.spacing.betweenSections),
            content = content,
        )
    }
}

@Composable
internal fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            title,
            Modifier.semantics { heading() },
            color = KairosTheme.colors.onSurface,
            style = KairosTheme.type.body.copy(fontWeight = FontWeight.SemiBold),
        )
        content()
    }
}

@Composable
internal fun Card(
    padding: PaddingValues,
    modifier: Modifier = Modifier,
    arrangement: Arrangement.Vertical = Arrangement.Top,
    content: @Composable ColumnScope.() -> Unit,
) = Column(
    modifier
        .fillMaxWidth()
        .elevated(KairosTheme.shapes.card, KairosTheme.colors.surface)
        .padding(padding),
    verticalArrangement = arrangement,
    content = content,
)

@Composable
internal fun Line() = HorizontalDivider(color = KairosTheme.colors.surfaceContainerHigh)

@Composable
private fun SwitchRow(@DrawableRes icon: Int, text: Int, checked: Boolean, onChange: (Boolean) -> Unit) =
    KairosSwitchRow(stringResource(text), checked, onChange, icon = icon)

/** Fila que abre otra pantalla y dice lo que hay elegido en ella. */
@Composable
internal fun LinkRow(@DrawableRes icon: Int, text: String, value: String?, onClick: () -> Unit) {
    val colors = KairosTheme.colors
    val type = KairosTheme.type
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(null, toneIndication(bleed = 10.dp), role = Role.Button, onClick = onClick)
            .heightIn(min = 64.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(icon), contentDescription = null, Modifier.size(22.dp), tint = colors.primary)
        // Con letra grande, lo elegido baja a otra línea.
        FlowRow(
            Modifier
                .weight(1f)
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text, Modifier.padding(end = 12.dp), color = colors.onSurface, style = type.body.copy(fontWeight = FontWeight.Medium))
            if (value != null) {
                Text(value, color = colors.onSurfaceVariant, style = type.support.copy(fontWeight = FontWeight.Normal))
            }
        }
        Icon(painterResource(R.drawable.ic_right), contentDescription = null, Modifier.size(18.dp), tint = colors.onSurfaceVariant)
    }
}

/** Los minutos de una fase. Lo elegido lleva el color de esa fase. */
@Composable
private fun Minutes(label: Int, options: List<Int>, selected: Int, accent: Color, onSelect: (Int) -> Unit) {
    val colors = KairosTheme.colors
    val type = KairosTheme.type
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(stringResource(label), color = colors.onSurfaceVariant, style = type.support.copy(fontWeight = FontWeight.Medium))
        Row(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(KairosTheme.spacing.betweenCards)) {
            options.forEach { minutes ->
                val chosen = minutes == selected
                val spoken = pluralStringResource(R.plurals.settings_minutes, minutes, minutes)
                Box(
                    Modifier
                        .weight(1f)
                        .heightIn(min = KairosTheme.spacing.minTouch)
                        .clip(KairosTheme.shapes.control)
                        .panel(KairosTheme.shapes.control, if (chosen) accent else colors.surfaceContainerHigh)
                        .selectable(chosen, role = Role.RadioButton) { onSelect(minutes) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        "$minutes",
                        Modifier.clearAndSetSemantics { contentDescription = spoken },
                        color = if (chosen) colors.onPrimary else colors.onSurface,
                        style = type.symbol.copy(fontSize = 18.sp, lineHeight = 23.sp),
                    )
                }
            }
        }
    }
}

@Preview(widthDp = 412, heightDp = 1200)
@Composable
private fun SettingsPreview() = KairosTheme { SettingsScreen(Settings(), GoogleStatus.CONNECTED, GoogleStatus.DISCONNECTED, {}, {}, {}, {}, {}, {}, noticesOn = false) }

@Preview(widthDp = 412, heightDp = 1600, fontScale = 2f)
@Composable
private fun SettingsLargeFontPreview() = KairosTheme { SettingsScreen(Settings(), GoogleStatus.DISCONNECTED, GoogleStatus.CONNECTED, {}, {}, {}, {}, {}, {}) }
