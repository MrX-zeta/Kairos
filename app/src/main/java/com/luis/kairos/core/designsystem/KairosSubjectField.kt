package com.luis.kairos.core.designsystem

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luis.kairos.R
import com.luis.kairos.core.data.Subject
import com.luis.kairos.core.data.SubjectColor

/** Elige una de las materias registradas. La elegida se ve con su color. */
@Composable
fun KairosSubjectField(
    subjects: List<Subject>,
    selected: Subject?,
    onSelect: (Subject) -> Unit,
    modifier: Modifier = Modifier,
    error: String? = null,
) {
    val colors = KairosTheme.colors
    var open by rememberSaveable { mutableStateOf(false) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        val label = stringResource(R.string.fab_subject)
        // La lee el campo, junto con la materia elegida.
        Text(label, Modifier.clearAndSetSemantics {}, color = colors.onSurfaceVariant, style = KairosTheme.type.data)
        BoxWithConstraints {
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 60.dp)
                    .pressable(KairosTheme.shapes.group, selected?.color?.container ?: colors.surface, Touch.TONE, flat = true, onClickLabel = label) { open = true }
                    .then(if (error != null) Modifier.border(FocusBorder, colors.error, KairosTheme.shapes.group) else Modifier)
                    .semantics { error?.let { error(it) } }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (selected == null) {
                    Text(
                        stringResource(R.string.subject_field_hint),
                        Modifier.weight(1f),
                        color = colors.onSurfaceVariant,
                        style = KairosTheme.type.body,
                    )
                } else {
                    Symbol(selected)
                    Text(
                        selected.name,
                        Modifier.weight(1f),
                        color = colors.onSubject,
                        overflow = TextOverflow.Ellipsis,
                        maxLines = if (KairosTheme.largeFont) 3 else 1,
                        style = KairosTheme.type.body.copy(fontWeight = FontWeight.SemiBold),
                    )
                }
                Icon(
                    painterResource(R.drawable.ic_down),
                    contentDescription = null,
                    Modifier.size(20.dp),
                    tint = selected?.color?.ink ?: colors.onSurfaceVariant,
                )
            }
            DropdownMenu(
                open,
                onDismissRequest = { open = false },
                Modifier.width(maxWidth),
                shape = KairosTheme.shapes.group,
                containerColor = colors.surfaceContainerHigh,
            ) {
                subjects.forEach { subject ->
                    DropdownMenuItem(
                        text = { Text(subject.name, color = colors.onSurface, style = KairosTheme.type.body) },
                        onClick = { open = false; onSelect(subject) },
                        // El ancho de «Wm», para que los nombres queden alineados.
                        leadingIcon = { Box(Modifier.width(48.dp)) { Symbol(subject) } },
                    )
                }
            }
        }
        if (error != null) {
            Text(
                error,
                Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                color = colors.onSurface,
                style = KairosTheme.type.label,
            )
        }
    }
}

/** Repite el nombre: TalkBack no lo lee. */
@Composable
private fun Symbol(subject: Subject) = FittedText(
    subject.symbol,
    KairosTheme.type.symbol.copy(fontSize = 26.sp, lineHeight = 32.sp),
    subject.color.ink,
    Modifier.clearAndSetSemantics {},
)

@Preview(widthDp = 380)
@Composable
private fun KairosSubjectFieldPreview() = KairosTheme {
    val subject = Subject(1, "Programación para Inteligencia Artificial", "IA", SubjectColor.VIOLET)
    Column(verticalArrangement = Arrangement.spacedBy(KairosTheme.spacing.screenMargin)) {
        KairosSubjectField(listOf(subject), subject, {})
        KairosSubjectField(listOf(subject), null, {}, error = "Falta la materia. Elígela de la lista.")
    }
}
