package com.luis.kairos.core.designsystem

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.luis.kairos.R

/** Fila que se toca: qué es y lo que tiene ahora. Con letra grande, [value] va debajo. */
@Composable
fun KairosRow(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    @DrawableRes icon: Int = R.drawable.ic_right,
    onClickLabel: String? = null,
    onLongClickLabel: String? = null,
    onLongClick: (() -> Unit)? = null,
    /** Si [value] es un nombre. */
    asWritten: Boolean = false,
    onClick: () -> Unit,
) {
    val colors = KairosTheme.colors
    val texts = @Composable { modifier: Modifier, align: TextAlign ->
        Text(label, color = colors.onSurface, style = KairosTheme.type.body.copy(fontWeight = FontWeight.Medium))
        Text(
            value,
            modifier,
            color = colors.onSurfaceVariant,
            textAlign = align,
            overflow = TextOverflow.Ellipsis,
            maxLines = 2,
            asWritten = asWritten,
            style = KairosTheme.type.support.copy(fontWeight = FontWeight.Normal),
        )
    }
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .pressable(
                KairosTheme.shapes.card,
                colors.surface,
                Touch.TONE,
                onClickLabel = onClickLabel,
                onLongClickLabel = onLongClickLabel,
                onLongClick = onLongClick,
                onClick = onClick,
            )
            .padding(start = 18.dp, top = 8.dp, end = 16.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (KairosTheme.largeFont) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) { texts(Modifier, TextAlign.Start) }
        } else {
            texts(Modifier.weight(1f), TextAlign.End)
        }
        Icon(painterResource(icon), contentDescription = null, Modifier.size(20.dp), tint = colors.onSurfaceVariant)
    }
}

@Preview(widthDp = 380)
@Composable
private fun KairosRowPreview() = KairosTheme {
    Column(verticalArrangement = Arrangement.spacedBy(KairosTheme.spacing.betweenCards)) {
        KairosRow("Temario", "Unidades 1 a 4.pdf") {}
        KairosRow("Temario", "Unidades 1 a 4 con las fechas de entrega de cada tarea del curso.pdf") {}
    }
}
