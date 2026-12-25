package com.luis.kairos.navigation

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.luis.kairos.R
import com.luis.kairos.core.data.AppStyle
import com.luis.kairos.core.designsystem.FittedText
import com.luis.kairos.core.designsystem.FocusBorder
import com.luis.kairos.core.designsystem.KairosTheme
import com.luis.kairos.core.designsystem.WordBar
import com.luis.kairos.core.designsystem.drawGlow
import com.luis.kairos.core.designsystem.primaryText
import com.luis.kairos.core.designsystem.rememberIndicator
import com.luis.kairos.core.designsystem.tint

/** Los cuatro destinos de la barra inferior. */
enum class TopDestination(val route: String, @param:StringRes val label: Int, @param:DrawableRes val icon: Int) {
    HOME("home", R.string.nav_home, R.drawable.ic_home),
    SESSIONS("sessions", R.string.nav_sessions, R.drawable.ic_calendar),
    NOTES("notes", R.string.notes_title, R.drawable.ic_book),
    STATS("stats", R.string.nav_stats, R.drawable.ic_stats),
}

@Composable
fun KairosBottomBar(current: TopDestination?, onSelect: (TopDestination) -> Unit, modifier: Modifier = Modifier) {
    val colors = KairosTheme.colors
    val margin = KairosTheme.spacing.screenMargin
    // Al salir de los cuatro destinos, el indicador se queda donde estaba mientras la barra se va.
    var last by remember { mutableIntStateOf(0) }
    if (current != null) last = current.ordinal
    val bar = modifier
        .fillMaxWidth()
        .background(colors.surface)
        // Los 16 dp de Figma, o lo que ocupe la barra del sistema si es más.
        .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets(bottom = margin)))
    if (KairosTheme.style == AppStyle.TERMINAL) {
        val words = TopDestination.entries.map { stringResource(it.label) }
        WordBar(words, last, current?.ordinal, { onSelect(TopDestination.entries[it]) }, bar.drawBehind { drawRect(colors.outline, size = size.copy(height = FocusBorder.toPx())) })
        return
    }
    val position = rememberIndicator(last)
    val glows = KairosTheme.style == AppStyle.LANTERN
    Row(
        bar
            .padding(horizontal = margin)
            .drawBehind {
                val cell = size.width / TopDestination.entries.size
                val center = (position.value + 0.5f) * cell
                val x = if (layoutDirection == LayoutDirection.Ltr) center else size.width - center
                val mark = Size(28.dp.toPx(), 4.dp.toPx())
                if (glows) scale(1f, 0.55f, Offset(x, mark.height / 2)) { drawGlow(colors.primary, Offset(x, mark.height / 2), mark.width, 0.4f) }
                drawRoundRect(colors.primary, Offset(x - mark.width / 2, 0f), mark, CornerRadius(mark.height / 2))
            }
            .selectableGroup(),
    ) {
        TopDestination.entries.forEachIndexed { index, destination ->
            val active = destination == current
            Column(
                Modifier
                    .weight(1f)
                    .heightIn(min = 72.dp)
                    .selectable(active, role = Role.Tab) { onSelect(destination) },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(
                    Modifier.padding(top = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        painterResource(destination.icon),
                        position.tint(index, colors.primary, colors.onSurfaceVariant),
                        contentDescription = null,
                        Modifier.size(22.dp),
                    )
                    FittedText(
                        stringResource(destination.label),
                        KairosTheme.type.label.copy(fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium),
                        position.tint(index, colors.primaryText, colors.onSurfaceVariant),
                        Modifier.padding(horizontal = 3.dp),
                    )
                }
            }
        }
    }
}

@Preview
@Composable
private fun KairosBottomBarPreview() = KairosTheme { KairosBottomBar(TopDestination.HOME, {}) }
