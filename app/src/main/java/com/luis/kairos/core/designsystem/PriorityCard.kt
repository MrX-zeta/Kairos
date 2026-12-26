package com.luis.kairos.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luis.kairos.R
import com.luis.kairos.core.data.AppStyle

/** En Inicio el color es prioridad, no materia. */
enum class PriorityLevel { NOW, HIGH, MEDIUM, NORMAL }

/**
 * Una materia como elemento de la tabla periódica. [detail] son las horas o los días para el examen;
 * [onClickLabel] es lo que TalkBack dice que pasa al tocarla.
 */
@Composable
fun PriorityCard(
    symbol: String,
    name: String,
    sessions: Int,
    detail: String,
    level: PriorityLevel,
    modifier: Modifier = Modifier,
    onClickLabel: String? = null,
    onClick: (() -> Unit)? = null,
) {
    val colors = KairosTheme.colors
    val type = KairosTheme.type
    val high = level == PriorityLevel.HIGH
    val text = if (high) colors.onTertiary else colors.onSurface
    val quiet = if (high) colors.onTertiary else colors.onSurfaceVariant
    val terminal = KairosTheme.style == AppStyle.TERMINAL
    // En Terminal la cuenta y la marca van sobre el borde, que baja para dejarles su lugar.
    val small = terminal && !KairosTheme.largeFont
    val top = if (small) 4.dp else 12.dp
    val color = when {
        high -> colors.tertiary
        level == PriorityLevel.NORMAL || terminal -> colors.surface
        else -> colors.surfaceContainerHigh
    }
    val onBorder = Modifier.onBorder(top, color)
    val sessionsText = pluralStringResource(R.plurals.session_count, sessions, sessions)
    Column(
        modifier
            .semantics(mergeDescendants = true) {}
            .titleRoom(12.dp)
            .pressable(
                KairosTheme.shapes.card,
                color,
                Touch.TONE,
                onClickLabel = onClickLabel,
                edge = if (level == PriorityLevel.NOW) colors.primary else colors.outline,
                onClick = onClick,
            )
            .padding(start = 14.dp, top = top, end = 12.dp, bottom = 14.dp),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 18.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            // Sobre el borde, cada uno se centra solo en la línea: el más alto no baja al otro.
            verticalAlignment = if (small && !high) Alignment.Top else Alignment.CenterVertically,
        ) {
            Text(
                "$sessions",
                onBorder.clearAndSetSemantics { contentDescription = sessionsText },
                color = quiet,
                style = if (terminal) type.data.copy(fontWeight = FontWeight.Bold) else type.data,
            )
            if (terminal) {
                Mark(level, onBorder)
            } else when (level) {
                PriorityLevel.NOW -> NowDot()
                PriorityLevel.HIGH, PriorityLevel.MEDIUM -> Icon(
                    painterResource(R.drawable.ic_calendar),
                    stringResource(R.string.priority_card_exam),
                    Modifier.size(15.dp),
                    tint = if (high) colors.onTertiary else colors.tertiaryText,
                )
                PriorityLevel.NORMAL -> {}
            }
        }
        FittedText(
            symbol,
            type.symbol,
            when (level) {
                PriorityLevel.NOW -> colors.primaryText
                PriorityLevel.MEDIUM -> colors.tertiaryText
                else -> text
            },
            Modifier.clearAndSetSemantics {},
            asWritten = true,
        )
        Text(
            name,
            color = text,
            overflow = TextOverflow.Ellipsis,
            // Con letra grande una palabra ya no cabe en una línea.
            maxLines = if (LocalDensity.current.fontScale > 1f) 2 else 1,
            asWritten = true,
            style = type.data.copy(fontWeight = FontWeight.SemiBold),
        )
        Text(
            detail,
            color = if (level == PriorityLevel.MEDIUM) colors.tertiaryText else quiet,
            style = type.label.copy(lineHeight = 19.sp),
        )
    }
}

/** En Terminal, `*` es la de ahora y `!`, la que tiene examen. */
@Composable
private fun Mark(level: PriorityLevel, modifier: Modifier) {
    if (level == PriorityLevel.NORMAL) return
    val colors = KairosTheme.colors
    val now = level == PriorityLevel.NOW
    val spoken = stringResource(if (now) R.string.priority_card_now else R.string.priority_card_exam)
    Text(
        if (now) "*" else "!",
        modifier.clearAndSetSemantics { contentDescription = spoken },
        color = when (level) {
            PriorityLevel.HIGH -> colors.onTertiary
            PriorityLevel.MEDIUM -> colors.tertiaryText
            else -> colors.primaryText
        },
        style = KairosTheme.type.title.copy(fontWeight = FontWeight.ExtraBold),
    )
}

@Composable
private fun NowDot() {
    val now = stringResource(R.string.priority_card_now)
    Box(
        Modifier
            .size(9.dp)
            .background(KairosTheme.colors.primaryText, CircleShape)
            .semantics { contentDescription = now },
    )
}

@Preview
@Composable
private fun PriorityCardPreview() = KairosTheme {
    Row(horizontalArrangement = Arrangement.spacedBy(KairosTheme.spacing.betweenCards)) {
        PriorityLevel.entries.forEach { PriorityCard("Da", "Datos", 12, "5.0 h", it, Modifier.width(121.dp)) }
    }
}
