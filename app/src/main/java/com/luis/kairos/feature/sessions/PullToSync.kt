package com.luis.kairos.feature.sessions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.pullToRefresh
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.luis.kairos.R
import com.luis.kairos.core.designsystem.KairosLoader
import com.luis.kairos.core.designsystem.KairosTheme
import com.luis.kairos.core.designsystem.Text
import kotlin.math.roundToInt

private val ZoneHeight = 92.dp

/** Jalar hacia abajo enciende la carátula marca por marca; al soltar, da vueltas mientras se busca. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PullToSync(syncing: Boolean, onSync: () -> Unit, content: @Composable () -> Unit) {
    val state = rememberPullToRefreshState()
    // Sin jalar no hay carátula: una escondida seguiría pidiendo cuadros.
    val visible by remember { derivedStateOf { state.distanceFraction > 0f } }
    Column(
        Modifier
            .fillMaxSize()
            .pullToRefresh(syncing, state, threshold = ZoneHeight, onRefresh = onSync),
    ) {
        if (visible || syncing) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clipToBounds()
                    .layout { measurable, constraints ->
                        val placeable = measurable.measure(constraints)
                        val height = (placeable.height * state.distanceFraction.coerceIn(0f, 1f)).roundToInt()
                        layout(placeable.width, height) { placeable.place(0, height - placeable.height) }
                    }
                    .heightIn(min = ZoneHeight)
                    .semantics { liveRegion = LiveRegionMode.Polite }
                    .padding(horizontal = KairosTheme.spacing.screenMargin),
                Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                Alignment.CenterVertically,
            ) {
                KairosLoader(progress = if (syncing) null else ({ state.distanceFraction }))
                if (syncing) {
                    Text(
                        stringResource(R.string.sync_running),
                        color = KairosTheme.colors.onSurfaceVariant,
                        style = KairosTheme.type.support,
                    )
                }
            }
        }
        content()
    }
}
