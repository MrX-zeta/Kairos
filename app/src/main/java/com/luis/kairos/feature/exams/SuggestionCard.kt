package com.luis.kairos.feature.exams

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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.luis.kairos.R
import com.luis.kairos.core.data.ExamSuggestion
import com.luis.kairos.core.data.Subject
import com.luis.kairos.core.data.SubjectColor
import com.luis.kairos.core.data.publishedDate
import com.luis.kairos.core.data.shortDate
import com.luis.kairos.core.designsystem.KairosTheme
import com.luis.kairos.core.designsystem.Text
import com.luis.kairos.core.designsystem.Touch
import com.luis.kairos.core.designsystem.pressable
import com.luis.kairos.core.designsystem.primaryText
import com.luis.kairos.core.designsystem.tertiaryText
import java.time.LocalDate

/** Un examen que se encontró en Classroom. Tocarla abre el formulario para corregirlo antes. */
@Composable
internal fun SuggestionCard(
    suggestion: ExamSuggestion,
    onAdd: () -> Unit,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = KairosTheme.colors
    val type = KairosTheme.type
    val resources = LocalResources.current
    Column(
        modifier
            .fillMaxWidth()
            .pressable(
                KairosTheme.shapes.card,
                colors.surfaceContainerHigh,
                Touch.TONE,
                onClickLabel = stringResource(R.string.suggestion_edit),
                onClick = onEdit,
            )
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(R.drawable.ic_cap), contentDescription = null, Modifier.size(18.dp), tint = colors.primaryText)
            Text(
                stringResource(R.string.suggestion_source),
                color = colors.primaryText,
                style = type.support.copy(fontWeight = FontWeight.SemiBold),
            )
        }
        Text(stringResource(R.string.suggestion_title, suggestion.subject.name), color = colors.onSurface, names = listOf(suggestion.subject.name), style = type.title)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(R.drawable.ic_calendar), contentDescription = null, Modifier.size(20.dp), tint = colors.tertiaryText)
            Text(resources.shortDate(suggestion.date), color = colors.tertiaryText, style = type.title)
        }
        Text(
            stringResource(R.string.suggestion_quote, resources.publishedDate(suggestion.published), suggestion.excerpt),
            color = colors.onSurfaceVariant,
            style = type.support.copy(fontWeight = FontWeight.Normal),
        )
        val dismiss = @Composable { modifier: Modifier ->
            Choice(stringResource(R.string.suggestion_dismiss), colors.surface, colors.onSurface, onDismiss, modifier)
        }
        val add = @Composable { modifier: Modifier ->
            Choice(stringResource(R.string.suggestion_add), colors.primary, colors.onPrimary, onAdd, modifier)
        }
        val gap = Arrangement.spacedBy(KairosTheme.spacing.betweenCards)
        // Lado a lado, con letra grande, uno se parte en dos renglones y el otro no.
        if (KairosTheme.largeFont) {
            Column(verticalArrangement = gap) {
                add(Modifier.fillMaxWidth())
                dismiss(Modifier.fillMaxWidth())
            }
        } else {
            Row(horizontalArrangement = gap) {
                dismiss(Modifier.weight(1f))
                add(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun Choice(text: String, color: Color, ink: Color, onClick: () -> Unit, modifier: Modifier) = Box(
    modifier
        .heightIn(min = KairosTheme.spacing.minTouch)
        .pressable(KairosTheme.shapes.control, color, Touch.SHRINK, flat = true, onClick = onClick)
        .padding(horizontal = 12.dp, vertical = 8.dp),
    contentAlignment = Alignment.Center,
) {
    Text(text, color = ink, textAlign = TextAlign.Center, style = KairosTheme.type.support.copy(fontWeight = FontWeight.SemiBold))
}

@Preview(widthDp = 412)
@Composable
private fun SuggestionCardPreview() = KairosTheme {
    SuggestionCard(
        ExamSuggestion(
            "1/1",
            Subject(1, "Cálculo", "Ca", SubjectColor.BLUE),
            LocalDate.of(2026, 11, 10),
            "El examen parcial será el martes",
            LocalDate.of(2026, 11, 5),
        ),
        {},
        {},
        {},
    )
}
