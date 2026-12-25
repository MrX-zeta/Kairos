package com.luis.kairos.core.designsystem

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.luis.kairos.R

/** Con menos alto que esto, como con el teclado en horizontal, el botón de guardar se desplaza con lo demás. */
private val MinFixedButtonHeight = 240.dp

/** Pantalla para crear o editar. Con [changed], salir sin guardar pide confirmación. Si va por pasos, [onBack] es el anterior. */
@Composable
fun KairosFormScreen(
    title: String,
    save: String?,
    ready: Boolean,
    changed: Boolean,
    onSave: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    scroll: ScrollState = rememberScrollState(),
    working: Boolean = false,
    discard: String = stringResource(R.string.form_discard_text),
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    /** La acción secundaria, bajo el botón. */
    below: (@Composable () -> Unit)? = null,
    fields: @Composable ColumnScope.() -> Unit,
) {
    val margin = KairosTheme.spacing.screenMargin
    var leaving by rememberSaveable { mutableStateOf(false) }
    BackHandler(onBack != null) { onBack?.invoke() }
    BackHandler(changed) { leaving = true }
    val button = @Composable {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (save != null) KairosButton(save, onSave, ready = ready, working = working)
            below?.invoke()
        }
    }
    Column(modifier.fillMaxSize()) {
        KairosSubscreenHeader(title, onClose = { if (changed) leaving = true else onClose() }, actions = actions)
        BoxWithConstraints {
            val fixedButton = maxHeight >= MinFixedButtonHeight
            Column {
                Column(
                    Modifier
                        .weight(1f)
                        .reliefScroll(scroll)
                        .padding(start = margin, top = 4.dp, end = margin, bottom = margin),
                    verticalArrangement = Arrangement.spacedBy(margin),
                ) {
                    fields()
                    if (!fixedButton) button()
                }
                if (fixedButton) Box(Modifier.padding(start = margin, end = margin, bottom = margin)) { button() }
            }
        }
    }
    if (leaving) {
        KairosDialog(
            stringResource(R.string.form_discard_title),
            discard,
            stringResource(R.string.form_discard),
            onConfirm = { leaving = false; onClose() },
            onDismiss = { leaving = false },
        )
    }
}

@Preview(widthDp = 412, heightDp = 500)
@Composable
private fun KairosFormScreenPreview() = KairosTheme {
    KairosFormScreen("Nuevo examen", "Guardar examen", ready = true, changed = false, {}, {}) {
        Text("Campos", color = KairosTheme.colors.onSurface)
    }
}
