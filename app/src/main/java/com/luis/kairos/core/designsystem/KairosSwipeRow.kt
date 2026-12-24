package com.luis.kairos.core.designsystem

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.AnchoredDraggableDefaults
import androidx.compose.foundation.gestures.AnchoredDraggableState
import androidx.compose.foundation.gestures.DraggableAnchors
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.anchoredDraggable
import androidx.compose.foundation.gestures.animateTo
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.luis.kairos.R
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

private val ActionWidth = 84.dp
private val SettleSpec = spring<Float>(stiffness = Spring.StiffnessMediumLow)

/**
 * Tarjeta que, al deslizarla a la izquierda, descubre Archivar y Eliminar. TalkBack tiene las
 * mismas dos como acciones de la tarjeta.
 */
@Composable
fun KairosSwipeRow(
    color: Color,
    onClick: () -> Unit,
    onArchive: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    onClickLabel: String? = null,
    content: @Composable RowScope.() -> Unit,
) {
    val colors = KairosTheme.colors
    val gap = KairosTheme.spacing.betweenCards
    val open = with(LocalDensity.current) { -(ActionWidth + gap).toPx() * 2 }
    val state = remember(open) {
        AnchoredDraggableState(
            false,
            DraggableAnchors {
                false at 0f
                true at open
            },
        )
    }
    val revealed by remember(state) { derivedStateOf { state.requireOffset() != 0f } }
    val spec = tween<Float>(KairosMotion.SCREEN_ENTER, easing = KairosMotion.easeOut)
    val scope = rememberCoroutineScope()
    val closeThen = { action: () -> Unit ->
        scope.launch { state.animateTo(false, spec) }
        action()
    }
    val archive = stringResource(R.string.swipe_archive)
    val delete = stringResource(R.string.swipe_delete)
    Box(modifier.fillMaxWidth()) {
        // En reposo no existen: ni asoman por las esquinas ni las encuentra TalkBack.
        if (revealed) {
            Row(Modifier.matchParentSize(), horizontalArrangement = Arrangement.spacedBy(gap, Alignment.End)) {
                SwipeAction(archive, R.drawable.ic_archive, colors.archive) { closeThen(onArchive) }
                SwipeAction(delete, R.drawable.ic_trash, colors.error) { closeThen(onDelete) }
            }
        }
        Row(
            Modifier
                .offset { IntOffset(state.requireOffset().roundToInt(), 0) }
                .anchoredDraggable(
                    state,
                    Orientation.Horizontal,
                    // Con resorte y no con duración fija: sigue con la velocidad del dedo.
                    flingBehavior = AnchoredDraggableDefaults.flingBehavior(state, animationSpec = SettleSpec),
                )
                .semantics(mergeDescendants = true) {
                    customActions = listOf(
                        CustomAccessibilityAction(archive) { onArchive(); true },
                        CustomAccessibilityAction(delete) { onDelete(); true },
                    )
                }
                .fillMaxWidth()
                .heightIn(min = 84.dp)
                .pressable(KairosTheme.shapes.card, color, Touch.TONE, onClickLabel = onClickLabel) {
                    if (state.currentValue) closeThen {} else onClick()
                }
                .padding(horizontal = 18.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = content,
        )
    }
}

@Composable
private fun SwipeAction(text: String, @DrawableRes icon: Int, color: Color, onClick: () -> Unit) {
    val content = KairosTheme.colors.onError
    Column(
        Modifier
            .width(ActionWidth)
            .fillMaxHeight()
            .pressable(KairosTheme.shapes.card, color, Touch.SHRINK, flat = true, onClick = onClick)
            .padding(4.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(painterResource(icon), contentDescription = null, Modifier.size(22.dp), tint = content)
        FittedText(text, KairosTheme.type.label.copy(fontWeight = FontWeight.SemiBold), content)
    }
}

@Preview(widthDp = 380)
@Composable
private fun KairosSwipeRowPreview() = KairosTheme {
    KairosSwipeRow(KairosTheme.colors.surfaceContainerHigh, {}, {}, {}) {
        Text("Redes", color = KairosTheme.colors.onSurface, style = KairosTheme.type.body)
    }
}
