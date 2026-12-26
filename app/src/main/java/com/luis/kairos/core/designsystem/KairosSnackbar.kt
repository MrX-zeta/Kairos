package com.luis.kairos.core.designsystem

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.luis.kairos.R
import kotlinx.coroutines.delay

/**
 * Aviso con acción opcional. Aparece cuando [message] deja de ser nulo y llama a [onDismiss] al
 * vencer su tiempo. [key] distingue dos avisos con el mismo texto, para que el segundo dure completo.
 */
@Composable
fun KairosSnackbar(
    message: String?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    action: String? = null,
    onAction: () -> Unit = {},
    key: Any? = message,
    @DrawableRes icon: Int = R.drawable.ic_check,
    /** El nombre que lleva [message]. */
    name: String? = null,
) {
    val accessibility = LocalAccessibilityManager.current
    val currentOnDismiss by rememberUpdatedState(onDismiss)
    LaunchedEffect(key) {
        if (message == null) return@LaunchedEffect
        delay(
            accessibility?.calculateRecommendedTimeoutMillis(
                KairosMotion.SNACKBAR_VISIBLE,
                containsIcons = true,
                containsText = true,
                containsControls = action != null,
            ) ?: KairosMotion.SNACKBAR_VISIBLE,
        )
        currentOnDismiss()
    }
    AnimatedContent(
        message?.let { Content(it, name, action, icon) },
        modifier.fillMaxWidth(),
        transitionSpec = {
            val enter = tween<Float>(KairosMotion.SNACKBAR_ENTER, easing = KairosMotion.easeOut)
            fadeIn(enter) + slideInVertically(tween(KairosMotion.SNACKBAR_ENTER, easing = KairosMotion.easeOut)) { it } togetherWith
                fadeOut(tween(KairosMotion.SCREEN_EXIT, easing = KairosMotion.easeOut)) +
                slideOutVertically(tween(KairosMotion.SCREEN_EXIT, easing = KairosMotion.easeOut)) { it } using
                SizeTransform(clip = false)
        },
        contentAlignment = Alignment.BottomCenter,
    ) { content ->
        if (content == null) return@AnimatedContent
        val colors = KairosTheme.colors
        val type = KairosTheme.type
        val (text, name, button, mark) = content
        val label = @Composable { modifier: Modifier ->
            Row(modifier, Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                Icon(painterResource(mark), contentDescription = null, Modifier.size(20.dp), tint = colors.inverseOnSurface)
                Text(text, Modifier.padding(vertical = 12.dp), color = colors.inverseOnSurface, names = listOfNotNull(name), style = type.support)
            }
        }
        val actionButton = @Composable { modifier: Modifier ->
            if (button != null) {
                Box(
                    modifier
                        .heightIn(min = KairosTheme.spacing.minTouch)
                        .pressable(KairosTheme.shapes.control, Color.Transparent, Touch.RIPPLE, flat = true, ink = colors.inverseOnSurface, onClick = onAction)
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(button, color = colors.inverseOnSurface, style = type.support.copy(fontWeight = FontWeight.SemiBold))
                }
            }
        }
        val frame = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .elevated(KairosTheme.shapes.control, colors.onSurface)
            .semantics { liveRegion = LiveRegionMode.Polite }
            .padding(start = 16.dp, end = 8.dp)
        // Con letra grande el botón va abajo: a un lado, aplastaría el texto hasta partir palabras.
        if (KairosTheme.largeFont) {
            Column(frame, Arrangement.Center) {
                label(Modifier)
                actionButton(Modifier.align(Alignment.End))
            }
        } else {
            Row(frame, Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                label(Modifier.weight(1f))
                actionButton(Modifier)
            }
        }
    }
}

private data class Content(val text: String, val name: String?, val action: String?, @param:DrawableRes val icon: Int)

@Preview
@Composable
private fun KairosSnackbarPreview() = KairosTheme {
    KairosSnackbar("Examen de Redes eliminado", {}, action = "Deshacer")
}
