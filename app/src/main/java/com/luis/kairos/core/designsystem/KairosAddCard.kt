package com.luis.kairos.core.designsystem

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.luis.kairos.R

/** Ocupa el lugar de lo que todavía no hay e invita a registrarlo. */
@Composable
fun KairosAddCard(title: String, text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = KairosTheme.colors
    Row(
        modifier
            .fillMaxWidth()
            .pressable(KairosTheme.shapes.card, colors.surfaceContainerHigh, Touch.TONE, onClick = onClick)
            .padding(KairosTheme.spacing.screenMargin),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(R.drawable.ic_plus), contentDescription = null, Modifier.size(22.dp), tint = colors.primaryText)
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, color = colors.onSurface, style = KairosTheme.type.title)
            Text(text, color = colors.onSurfaceVariant, style = KairosTheme.type.support)
        }
    }
}

@Preview
@Composable
private fun KairosAddCardPreview() = KairosTheme {
    KairosAddCard("Registra tu primera materia", "Aquí verás sus sesiones y exámenes.", {})
}
