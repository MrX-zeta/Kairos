package com.luis.kairos.core.designsystem

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.luis.kairos.R

/** Encabezado de lo que se abre encima de otra pantalla. Con [back] lleva una flecha; un formulario, que se puede descartar, una X. */
@Composable
fun KairosSubscreenHeader(
    title: String,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    back: Boolean = false,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        KairosIconButton(
            if (back) R.drawable.ic_back else R.drawable.ic_close,
            stringResource(if (back) R.string.search_back else R.string.fab_close),
            onClose,
        )
        Text(
            title,
            Modifier
                .weight(1f)
                .semantics { heading() },
            color = KairosTheme.colors.onSurface,
            style = KairosTheme.type.subscreenTitle,
        )
        actions()
    }
}

/** Botón que solo lleva su ícono. Con [filled] va sobre `superficie`. */
@Composable
fun KairosIconButton(
    @DrawableRes icon: Int,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    filled: Boolean = false,
    size: Dp = if (filled) 20.dp else 24.dp,
    tint: Color = KairosTheme.colors.onSurface,
) {
    val colors = KairosTheme.colors
    Box(
        modifier
            .size(KairosTheme.spacing.minTouch)
            .pressable(
                KairosTheme.shapes.card,
                if (filled) colors.surface else Color.Transparent,
                Touch.RIPPLE,
                flat = !filled,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(icon), description, Modifier.size(size), tint = tint)
    }
}

@Preview
@Composable
private fun KairosHeaderPreview() = KairosTheme {
    Column {
        KairosSubscreenHeader("Editar materia", {}) { KairosIconButton(R.drawable.ic_trash, "Eliminar", {}) }
        KairosIconButton(R.drawable.ic_search, "Buscar", {}, filled = true)
    }
}
