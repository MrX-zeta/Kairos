package com.luis.kairos.core.designsystem

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luis.kairos.R
import com.luis.kairos.core.data.SESSION_COUNT_RANGE

/** Cuántas sesiones, de una en una, y qué significan. */
@Composable
fun KairosSessionCount(title: String, detail: String, count: Int, onChange: (Int) -> Unit, modifier: Modifier = Modifier) {
    val colors = KairosTheme.colors
    val type = KairosTheme.type
    val text = @Composable { modifier: Modifier ->
        Column(modifier, verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, color = colors.onSurface, style = type.body.copy(fontWeight = FontWeight.SemiBold))
            Text(detail, color = colors.onSurfaceVariant, style = type.data.copy(fontWeight = FontWeight.Normal))
        }
    }
    val stepper = @Composable {
        val spoken = pluralStringResource(R.plurals.session_count, count, count)
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            StepButton(R.drawable.ic_minus, stringResource(R.string.session_fewer), count > SESSION_COUNT_RANGE.first) { onChange(count - 1) }
            Box(
                Modifier
                    .defaultMinSize(KairosTheme.spacing.minTouch, KairosTheme.spacing.minTouch)
                    .clearAndSetSemantics {
                        contentDescription = spoken
                        liveRegion = LiveRegionMode.Polite
                    },
                contentAlignment = Alignment.Center,
            ) {
                FittedText("$count", type.symbol.copy(fontSize = 26.sp, lineHeight = 32.sp), colors.onSurface)
            }
            StepButton(R.drawable.ic_plus, stringResource(R.string.session_more), count < SESSION_COUNT_RANGE.last) { onChange(count + 1) }
        }
    }
    val card = modifier
        .fillMaxWidth()
        .elevated(KairosTheme.shapes.card, colors.surface)
        .heightIn(min = 88.dp)
        .padding(start = 18.dp, top = 16.dp, end = 12.dp, bottom = 16.dp)
    if (KairosTheme.largeFont) {
        Column(card, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            text(Modifier)
            stepper()
        }
    } else {
        Row(card, horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            text(Modifier.weight(1f))
            stepper()
        }
    }
}

@Composable
private fun StepButton(@DrawableRes icon: Int, description: String, enabled: Boolean, onClick: () -> Unit) {
    val colors = KairosTheme.colors
    Box(
        Modifier
            .size(KairosTheme.spacing.minTouch)
            .then(
                if (enabled) {
                    Modifier.pressable(KairosTheme.shapes.control, colors.surfaceContainerHigh, Touch.RIPPLE, flat = true, onClick = onClick)
                } else {
                    Modifier
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painterResource(icon),
            // En el tope ya no es un botón.
            description.takeIf { enabled },
            Modifier.size(20.dp),
            tint = if (enabled) colors.onSurface else colors.onSurfaceVariant.copy(alpha = 0.5f),
        )
    }
}

@Preview(widthDp = 412)
@Composable
private fun KairosSessionCountPreview() = KairosTheme { KairosSessionCount("Sesiones para estudiar", "Unas 2 horas y media", 6, {}) }
