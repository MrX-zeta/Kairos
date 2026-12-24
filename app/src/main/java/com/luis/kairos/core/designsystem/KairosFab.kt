package com.luis.kairos.core.designsystem

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.luis.kairos.R

/**
 * Botón de agregar con sus tres acciones. Ocupa toda la pantalla para oscurecerla al abrirse;
 * cerrado, deja pasar los toques. [bottomPadding] es lo que mide la barra inferior.
 */
@Composable
fun KairosFab(
    onAddSession: () -> Unit,
    onAddExam: () -> Unit,
    onAddSubject: () -> Unit,
    modifier: Modifier = Modifier,
    bottomPadding: Dp = 0.dp,
) {
    val colors = KairosTheme.colors
    var open by rememberSaveable { mutableStateOf(false) }
    val close = stringResource(R.string.fab_close)
    BackHandler(open) { open = false }
    Box(modifier.fillMaxSize()) {
        AnimatedVisibility(
            open,
            enter = KairosMotion.screenEnter,
            exit = KairosMotion.screenExit,
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(colors.scrim.copy(alpha = SCRIM))
                    .clickable(interactionSource = null, indication = null) { open = false }
                    .semantics { contentDescription = close },
            )
        }
        Column(
            Modifier
                .align(Alignment.BottomEnd)
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                .padding(KairosTheme.spacing.screenMargin)
                .padding(bottom = bottomPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.End,
        ) {
            // La cascada empieza por la más cercana al botón.
            FabAction(open, 2, R.string.fab_session, R.drawable.ic_clock) { open = false; onAddSession() }
            FabAction(open, 1, R.string.fab_exam, R.drawable.ic_calendar) { open = false; onAddExam() }
            FabAction(open, 0, R.string.fab_subject, R.drawable.ic_book) { open = false; onAddSubject() }
            FabToggle(open) { open = !open }
        }
    }
}

/** El signo gira a una X y el color cambia a la par, leídos al dibujar. */
@Composable
private fun FabToggle(open: Boolean, onClick: () -> Unit) {
    val colors = KairosTheme.colors
    val turn = animateFloatAsState(if (open) 1f else 0f, tween(KairosMotion.ICON_SWAP, easing = KairosMotion.easeOut))
    Box(
        Modifier
            .size(56.dp)
            .pressable(CircleShape, if (open) colors.surfaceContainerHigh else colors.primary, Touch.SHRINK, onClick = onClick)
            .drawBehind {
                // El color de antes se desvanece encima del nuevo.
                drawRect(if (open) colors.primary else colors.surfaceContainerHigh, alpha = if (open) 1 - turn.value else turn.value)
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painterResource(R.drawable.ic_plus),
            { lerp(colors.onPrimary, colors.onSurface, turn.value) },
            stringResource(if (open) R.string.fab_close else R.string.fab_open),
            Modifier
                .size(26.dp)
                .graphicsLayer { rotationZ = turn.value * 45 },
        )
    }
}

@Composable
private fun FabAction(
    visible: Boolean,
    order: Int,
    @StringRes label: Int,
    @DrawableRes icon: Int,
    onClick: () -> Unit,
) {
    val delay = order * KairosMotion.STAGGER
    AnimatedVisibility(
        visible,
        enter = fadeIn(tween(KairosMotion.ICON_SWAP, delay, KairosMotion.easeOut)) +
            slideInVertically(tween(KairosMotion.ICON_SWAP, delay, KairosMotion.easeOut)) { it / 2 },
        exit = fadeOut(tween(KairosMotion.PRESS, easing = KairosMotion.easeOut)) +
            slideOutVertically(tween(KairosMotion.PRESS, easing = KairosMotion.easeOut)) { it / 2 },
    ) {
        val interaction = remember { MutableInteractionSource() }
        val press = rememberPress(interaction)
        Row(
            Modifier
                .shrink(press)
                .clickable(interaction, indication = null, role = Role.Button, onClick = onClick),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val colors = KairosTheme.colors
            Text(
                stringResource(label),
                Modifier
                    .background(colors.surfaceContainerHigh, KairosTheme.shapes.tab)
                    .padding(horizontal = 14.dp, vertical = 11.dp),
                color = colors.onSurface,
                style = KairosTheme.type.support.copy(fontWeight = FontWeight.SemiBold),
            )
            Box(
                Modifier
                    .size(56.dp)
                    .elevated(KairosTheme.shapes.card, colors.surfaceContainerHigh, press)
                    .clip(KairosTheme.shapes.card)
                    .indication(interaction, LocalIndication.current),
                contentAlignment = Alignment.Center,
            ) {
                Icon(painterResource(icon), contentDescription = null, Modifier.size(22.dp), tint = colors.primaryText)
            }
        }
    }
}

private const val SCRIM = 0.6f

/** Lo que se deja libre abajo para que el botón no tape lo último de una lista: su alto y sus márgenes. */
val FabClearance = 88.dp

@Preview(heightDp = 360, widthDp = 412)
@Composable
private fun KairosFabPreview() = KairosTheme { KairosFab({}, {}, {}) }
