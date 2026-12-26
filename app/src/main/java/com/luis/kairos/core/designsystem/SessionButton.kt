package com.luis.kairos.core.designsystem

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luis.kairos.R
import com.luis.kairos.core.data.AppStyle

enum class SessionAction(@param:StringRes internal val label: Int, @param:DrawableRes internal val icon: Int, internal val mark: String) {
    START(R.string.timer_start, R.drawable.ic_play, ">"),
    PAUSE(R.string.timer_pause, R.drawable.ic_pause, "||"),
    RESUME(R.string.timer_resume, R.drawable.ic_play, ">"),
    BREAK(R.string.timer_rest, R.drawable.ic_skip, ">>"),
    FOCUS(R.string.timer_concentrate, R.drawable.ic_skip, ">>"),
}

/**
 * Empezar, Pausa y Reanudar van en `texto`; los que cambian de fase, en `elevada` con el color de esa fase.
 * Sin [onClick] es solo el dibujo. En Terminal, un signo hace de ícono y el borde lleva el color de la fase.
 */
@Composable
fun SessionButton(action: SessionAction, onClick: (() -> Unit)?, modifier: Modifier = Modifier) {
    val colors = KairosTheme.colors
    val skips = action == SessionAction.BREAK || action == SessionAction.FOCUS
    val terminal = KairosTheme.style == AppStyle.TERMINAL
    val ink = when (action) {
        SessionAction.BREAK -> colors.secondaryText
        SessionAction.FOCUS -> colors.primaryText
        else -> colors.inverseOnSurface
    }
    Row(
        modifier
            .heightIn(min = 76.dp)
            .pressable(
                KairosTheme.shapes.card,
                when {
                    !skips -> colors.onSurface
                    terminal -> colors.surface
                    else -> colors.surfaceContainerHigh
                },
                Touch.SHRINK,
                edge = when (action) {
                    SessionAction.BREAK -> colors.secondary
                    SessionAction.FOCUS -> colors.primary
                    else -> colors.outline
                },
                onClick = onClick,
            )
            .padding(KairosTheme.spacing.betweenCards),
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val label = stringResource(action.label)
        if (terminal) {
            FittedText(
                "${action.mark} ${shown(label)}",
                KairosTheme.type.title.copy(fontSize = 17.sp, fontWeight = if (skips) FontWeight.Bold else FontWeight.ExtraBold),
                ink,
                Modifier.weight(1f, fill = false).spoken(label),
            )
            return@Row
        }
        AnimatedContent(
            action.icon,
            transitionSpec = {
                val spec = tween<Float>(KairosMotion.ICON_SWAP, easing = KairosMotion.easeOut)
                val exit = tween<Float>(KairosMotion.VIEW_EXIT, easing = KairosMotion.easeOut)
                fadeIn(spec) + scaleIn(spec, ICON_SCALE) togetherWith fadeOut(exit) + scaleOut(exit, ICON_SCALE)
            },
        ) {
            Icon(
                painterResource(it),
                contentDescription = null,
                Modifier.size(22.dp),
                tint = ink,
            )
        }
        FittedText(
            label,
            KairosTheme.type.button,
            if (skips) colors.onSurface else colors.inverseOnSurface,
            Modifier.weight(1f, fill = false),
        )
    }
}

private const val ICON_SCALE = 0.8f

@Preview
@Composable
private fun SessionButtonPreview() = KairosTheme {
    Row(horizontalArrangement = Arrangement.spacedBy(KairosTheme.spacing.betweenCards)) {
        SessionAction.entries.forEach { SessionButton(it, {}) }
    }
}
