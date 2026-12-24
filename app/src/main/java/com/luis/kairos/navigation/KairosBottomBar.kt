package com.luis.kairos.navigation

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.luis.kairos.R
import com.luis.kairos.core.designsystem.FittedText
import com.luis.kairos.core.designsystem.KairosTheme
import com.luis.kairos.core.designsystem.primaryText

/** Los tres destinos de la barra inferior. */
enum class TopDestination(val route: String, @param:StringRes val label: Int, @param:DrawableRes val icon: Int) {
    HOME("home", R.string.nav_home, R.drawable.ic_home),
    SESSIONS("sessions", R.string.nav_sessions, R.drawable.ic_calendar),
    STATS("stats", R.string.nav_stats, R.drawable.ic_stats),
}

@Composable
fun KairosBottomBar(current: TopDestination?, onSelect: (TopDestination) -> Unit, modifier: Modifier = Modifier) {
    val colors = KairosTheme.colors
    val margin = KairosTheme.spacing.screenMargin
    Row(
        modifier
            .fillMaxWidth()
            .background(colors.surface)
            // Los 16 dp de Figma, o lo que ocupe la barra del sistema si es más.
            .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets(bottom = margin)))
            .padding(horizontal = margin)
            .selectableGroup(),
    ) {
        TopDestination.entries.forEach { destination ->
            val active = destination == current
            Column(
                Modifier
                    .weight(1f)
                    .heightIn(min = 72.dp)
                    .selectable(active, role = Role.Tab) { onSelect(destination) },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    Modifier
                        .size(width = 28.dp, height = 4.dp)
                        .background(if (active) colors.primary else Color.Transparent, CircleShape),
                )
                Column(
                    Modifier.padding(top = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(painterResource(destination.icon), contentDescription = null, Modifier.size(22.dp), tint = if (active) colors.primary else colors.onSurfaceVariant)
                    FittedText(
                        stringResource(destination.label),
                        KairosTheme.type.label.copy(fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium),
                        if (active) colors.primaryText else colors.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Preview
@Composable
private fun KairosBottomBarPreview() = KairosTheme { KairosBottomBar(TopDestination.HOME, {}) }
