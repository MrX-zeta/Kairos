package com.luis.kairos.feature.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.luis.kairos.R
import com.luis.kairos.core.data.AppMode
import com.luis.kairos.core.data.AppStyle
import com.luis.kairos.core.data.AppTheme
import com.luis.kairos.core.data.Phase
import com.luis.kairos.core.data.suggestSymbol
import com.luis.kairos.core.designsystem.FocusBorder
import com.luis.kairos.core.designsystem.KairosSegmented
import com.luis.kairos.core.designsystem.KairosTheme
import com.luis.kairos.core.designsystem.PriorityCard
import com.luis.kairos.core.designsystem.PriorityLevel
import com.luis.kairos.core.designsystem.SessionAction
import com.luis.kairos.core.designsystem.SessionButton
import com.luis.kairos.core.designsystem.SessionClock
import com.luis.kairos.core.designsystem.Text
import com.luis.kairos.core.designsystem.colorScheme
import com.luis.kairos.core.designsystem.elevated
import com.luis.kairos.core.designsystem.isLight
import com.luis.kairos.core.designsystem.panel
import com.luis.kairos.core.timer.SESSIONS_PER_CYCLE

@Composable
fun AppearanceScreen(viewModel: SettingsViewModel, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val settings by viewModel.uiState.collectAsStateWithLifecycle()
    AppearanceScreen(
        settings.theme,
        settings.mode,
        { theme -> viewModel.update { it.copy(theme = theme) } },
        { mode -> viewModel.update { it.copy(mode = mode) } },
        onBack,
        modifier,
    )
}

@Composable
internal fun AppearanceScreen(
    theme: AppTheme,
    mode: AppMode,
    onSelect: (AppTheme) -> Unit,
    onMode: (AppMode) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val gap = Arrangement.spacedBy(KairosTheme.spacing.betweenCards)
    Subscreen(stringResource(R.string.appearance), onBack, modifier) {
        Section(stringResource(R.string.appearance_style)) {
            Row(Modifier.selectableGroup(), horizontalArrangement = gap) {
                AppStyle.entries.forEach { style ->
                    val chosen = style == theme.style
                    // Un estilo nuevo empieza en su primer color.
                    val shown = if (chosen) theme else AppTheme.entries.first { it.style == style }
                    OptionCard(chosen, { if (!chosen) onSelect(shown) }, Modifier.weight(1f)) { StyleOption(shown, chosen) }
                }
            }
        }
        Section(stringResource(R.string.appearance_color, stringResource(theme.style.label))) {
            Row(
                // Iguala el alto de las tarjetas aunque una lleve dos líneas de texto.
                Modifier
                    .height(IntrinsicSize.Min)
                    .selectableGroup(),
                horizontalArrangement = gap,
            ) {
                AppTheme.entries.filter { it.style == theme.style }.forEach { option ->
                    val chosen = option == theme
                    OptionCard(
                        chosen,
                        { onSelect(option) },
                        Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    ) { ColorOption(option, chosen) }
                }
            }
        }
        Section(stringResource(R.string.appearance_mode)) {
            KairosSegmented(
                AppMode.entries.map { stringResource(it.label) },
                mode.ordinal,
                { onMode(AppMode.entries[it]) },
                role = Role.RadioButton,
            )
        }
    }
}

/** Tarjeta de una sola opción entre varias. */
@Composable
private fun OptionCard(selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val colors = KairosTheme.colors
    val shape = KairosTheme.shapes.card
    Column(
        modifier
            .elevated(shape, if (selected) colors.surfaceContainerHigh else colors.surface)
            .then(if (selected) Modifier.border(FocusBorder, colors.primary, shape) else Modifier)
            .clip(shape)
            .selectable(selected, role = Role.RadioButton, onClick = onClick),
        content = content,
    )
}

@Composable
private fun StyleOption(theme: AppTheme, selected: Boolean) {
    val colors = KairosTheme.colors
    val type = KairosTheme.type
    Column(Modifier.padding(start = 12.dp, top = 12.dp, end = 12.dp, bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        HomePreview(theme)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(stringResource(theme.style.label), color = colors.onSurface, style = type.title)
                Text(
                    stringResource(theme.style.detail),
                    color = colors.onSurfaceVariant,
                    style = type.label.copy(fontWeight = FontWeight.Normal),
                )
            }
            if (selected) ChosenMark()
        }
    }
}

/** La palomita de lo elegido. */
@Composable
internal fun ChosenMark() = Box(
    Modifier
        .size(24.dp)
        .panel(KairosTheme.shapes.circle, KairosTheme.colors.primary),
    contentAlignment = Alignment.Center,
) {
    Icon(painterResource(R.drawable.ic_check), contentDescription = null, Modifier.size(15.dp), tint = KairosTheme.colors.onPrimary)
}

@Composable
private fun ColorOption(theme: AppTheme, selected: Boolean) {
    val sample = theme.colorScheme(KairosTheme.colors.isLight)
    Column(Modifier.padding(start = 10.dp, top = 10.dp, end = 10.dp, bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(60.dp)
                .background(sample.background, KairosTheme.shapes.tab),
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            listOf(sample.primary, sample.secondary, sample.tertiary).forEach {
                Spacer(
                    Modifier
                        .size(22.dp)
                        .background(it, KairosTheme.shapes.circle),
                )
            }
        }
        Text(
            stringResource(theme.label),
            Modifier.fillMaxWidth(),
            color = KairosTheme.colors.onSurface,
            textAlign = TextAlign.Center,
            style = KairosTheme.type.data.copy(fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium),
        )
    }
}

/** Ancho de Inicio en Figma: la vista previa lo dibuja completo y lo encoge. */
private const val HOME_WIDTH = 412f

/** Inicio en pequeño, con sus componentes de verdad y datos de ejemplo. */
@Composable
private fun HomePreview(theme: AppTheme) = KairosTheme(theme, KairosTheme.colors.isLight) {
    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .aspectRatio(162f / 286f)
            .clip(KairosTheme.shapes.tab)
            .background(KairosTheme.colors.background)
            .clearAndSetSemantics {},
    ) {
        CompositionLocalProvider(LocalDensity provides Density(constraints.maxWidth / HOME_WIDTH, fontScale = 1f)) {
            val gap = Arrangement.spacedBy(KairosTheme.spacing.betweenCards)
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = KairosTheme.spacing.screenMargin, vertical = 8.dp),
                verticalArrangement = gap,
            ) {
                SessionClock(
                    Phase.FOCUS,
                    idle = false,
                    paused = false,
                    { 1_104_000 },
                    1_500_000,
                    session = 2,
                    SESSIONS_PER_CYCLE,
                    stringResource(R.string.sample_subject_data),
                    stringResource(R.string.timer_focus),
                    stringResource(R.string.home_session_short, 2),
                    stringResource(R.string.timer_session, 2),
                    pluralStringResource(R.plurals.home_next_break, 5, 5),
                    Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    still = true,
                )
                Row(horizontalArrangement = gap) {
                    SessionButton(SessionAction.PAUSE, onClick = null, Modifier.weight(1f))
                    SessionButton(SessionAction.BREAK, onClick = null, Modifier.weight(1f))
                }
                Row(Modifier.heightIn(min = 128.dp), horizontalArrangement = gap) {
                    val studied = stringResource(R.string.home_hours, 5.0)
                    Sample(R.string.sample_subject_data, 12, studied, PriorityLevel.NOW, Modifier.weight(1f))
                    Sample(
                        R.string.sample_subject_networks, 4,
                        pluralStringResource(R.plurals.home_exam_in_days, 6, 6), PriorityLevel.HIGH, Modifier.weight(1f),
                    )
                    Sample(
                        R.string.sample_subject_calculus, 8,
                        pluralStringResource(R.plurals.home_exam_in_days, 15, 15), PriorityLevel.MEDIUM, Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun Sample(@StringRes name: Int, sessions: Int, detail: String, level: PriorityLevel, modifier: Modifier) =
    stringResource(name).let { PriorityCard(suggestSymbol(it), it, sessions, detail, level, modifier) }

@get:StringRes
private val AppStyle.label
    get() = when (this) {
        AppStyle.KAIROS -> R.string.app_name
        AppStyle.CESIUM -> R.string.style_cesium
        AppStyle.TERMINAL -> R.string.style_terminal
        AppStyle.LANTERN -> R.string.style_lantern
    }

@get:StringRes
private val AppStyle.detail
    get() = when (this) {
        AppStyle.KAIROS -> R.string.style_kairos_detail
        AppStyle.CESIUM -> R.string.style_cesium_detail
        AppStyle.TERMINAL -> R.string.style_terminal_detail
        AppStyle.LANTERN -> R.string.style_lantern_detail
    }

@get:StringRes
private val AppMode.label
    get() = when (this) {
        AppMode.SYSTEM -> R.string.mode_system
        AppMode.LIGHT -> R.string.mode_light
        AppMode.DARK -> R.string.mode_dark
    }

@get:StringRes
private val AppTheme.label
    get() = when (this) {
        AppTheme.EMBER -> R.string.theme_ember
        AppTheme.STEEL -> R.string.theme_steel
        AppTheme.BONE -> R.string.theme_bone
        AppTheme.GROUPS -> R.string.theme_groups
        AppTheme.BLUE_LINE -> R.string.theme_blue_line
        AppTheme.PALE_GOLD -> R.string.theme_pale_gold
        AppTheme.AMBER -> R.string.theme_amber
        AppTheme.MAGENTA -> R.string.theme_magenta
        AppTheme.MINT -> R.string.theme_mint
        AppTheme.WILL -> R.string.theme_will
        AppTheme.FEAR -> R.string.theme_fear
        AppTheme.HOPE -> R.string.theme_hope
    }

/** «Kairos, Brasa» */
@Composable
internal fun AppTheme.fullName() = stringResource(R.string.settings_theme, stringResource(style.label), stringResource(label))

@Preview(widthDp = 412, heightDp = 917)
@Composable
private fun AppearancePreview() = KairosTheme { AppearanceScreen(AppTheme.EMBER, AppMode.DARK, {}, {}, {}) }

@Preview(widthDp = 412, heightDp = 917)
@Composable
private fun AppearanceCesiumPreview() = KairosTheme(AppTheme.BLUE_LINE, light = true) { AppearanceScreen(AppTheme.BLUE_LINE, AppMode.LIGHT, {}, {}, {}) }
