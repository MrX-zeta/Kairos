package com.luis.kairos.core.designsystem

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.luis.kairos.R

private val MaxWidth = 348.dp

/**
 * Pide una decisión. La plataforma lo cierra con Atrás, con Esc y al tocar fuera. Sin [cancel] lleva un solo botón.
 * Con [danger], el que confirma va en rojo: borra o pierde algo.
 */
@Composable
fun KairosDialog(
    title: String,
    text: String,
    confirm: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    cancel: String? = stringResource(R.string.dialog_cancel),
    danger: Boolean = true,
    /** Los nombres que lleva el texto. */
    names: List<String> = emptyList(),
) {
    // El ancho va fijo y no con margen: el margen contaría como tocar dentro.
    val screen = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp() }
    val width = minOf(MaxWidth, screen - KairosTheme.spacing.screenMargin * 4)
    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false)) {
        DialogCard(title, text, confirm, cancel, onConfirm, onDismiss, modifier.width(width), danger, names)
    }
}

@Composable
private fun DialogCard(
    title: String,
    text: String,
    confirm: String,
    cancel: String?,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    danger: Boolean = true,
    names: List<String> = emptyList(),
) {
    val colors = KairosTheme.colors
    val type = KairosTheme.type
    Column(
        modifier
            .elevated(KairosTheme.shapes.dialog, colors.surfaceContainerHigh)
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(title, Modifier.semantics { heading() }, color = colors.onSurface, names = names, style = type.dialogTitle)
        Text(text, color = colors.onSurfaceVariant, names = names, style = type.body.copy(lineHeight = 22.sp))
        Row(
            Modifier.padding(top = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(KairosTheme.spacing.betweenCards),
        ) {
            if (cancel != null) DialogButton(cancel, colors.surface, colors.onSurface, onDismiss, Modifier.weight(1f))
            DialogButton(
                confirm,
                if (danger) colors.error else colors.primary,
                if (danger) colors.onError else colors.onPrimary,
                onConfirm,
                Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun DialogButton(text: String, container: Color, content: Color, onClick: () -> Unit, modifier: Modifier) {
    Box(
        modifier
            .heightIn(min = 52.dp)
            .pressable(KairosTheme.shapes.group, container, Touch.SHRINK, flat = true, onClick = onClick)
            .padding(KairosTheme.spacing.betweenCards),
        contentAlignment = Alignment.Center,
    ) {
        FittedText(text, KairosTheme.type.dialogButton, content)
    }
}

@Preview
@Composable
private fun KairosDialogPreview() = KairosTheme {
    DialogCard("¿Eliminar el examen de Redes?", "También se borran sus dos avisos.", "Eliminar", "Cancelar", {}, {}, Modifier.width(MaxWidth))
}
