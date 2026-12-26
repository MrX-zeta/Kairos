package com.luis.kairos.core.designsystem

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luis.kairos.core.data.Subject
import com.luis.kairos.core.data.SubjectColor

/** Bloque de materia para el horario y los formularios. */
@Composable
fun SubjectCard(
    subject: Subject,
    schedule: String,
    modifier: Modifier = Modifier,
    onClickLabel: String? = null,
    onClick: (() -> Unit)? = null,
) {
    val type = KairosTheme.type
    val ink = subject.color.ink
    Row(
        modifier
            .semantics(mergeDescendants = true) {}
            .heightIn(min = 116.dp)
            .height(IntrinsicSize.Min)
            .pressable(KairosTheme.shapes.card, subject.color.container, Touch.TONE, onClickLabel = onClickLabel, edge = ink, onClick = onClick)
            .padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // El símbolo repite el nombre: TalkBack no lo lee.
        Text(
            subject.symbol,
            Modifier
                .widthIn(min = 56.dp)
                .clearAndSetSemantics {},
            color = ink,
            softWrap = false,
            asWritten = true,
            style = type.symbol.copy(lineHeight = 44.sp),
        )
        Column(
            Modifier
                .weight(1f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(subject.name, color = KairosTheme.colors.onSubject, asWritten = true, style = type.title.copy(lineHeight = 22.sp))
            Column(
                Modifier.padding(top = KairosTheme.spacing.betweenCards),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                subject.teacher?.let { Text(it, color = ink, asWritten = true, style = type.data.copy(fontWeight = FontWeight.Normal)) }
                Text(schedule, color = ink, style = type.data)
            }
        }
    }
}

/** Celdas de dos en dos o, con letra grande, una por fila. Las de una fila miden lo mismo. */
@Composable
fun <T> CellGrid(items: List<T>, id: (T) -> Long, modifier: Modifier = Modifier, cell: @Composable (T, Modifier) -> Unit) {
    val gap = Arrangement.spacedBy(KairosTheme.spacing.betweenCards)
    val columns = if (KairosTheme.largeFont) 1 else 2
    Column(modifier, verticalArrangement = gap) {
        items.chunked(columns).forEach { row ->
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = gap) {
                row.forEach { item ->
                    key(id(item)) {
                        cell(
                            item,
                            Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                        )
                    }
                }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** Celda de materia para la lista. [top] va arriba y [foot], bajo el nombre. */
@Composable
fun SubjectCell(
    subject: Subject,
    top: String,
    modifier: Modifier = Modifier,
    foot: String? = subject.teacher,
    onClickLabel: String? = null,
    onClick: (() -> Unit)? = null,
) {
    val type = KairosTheme.type
    val ink = subject.color.ink
    Column(
        modifier
            .semantics(mergeDescendants = true) {}
            .heightIn(min = 158.dp)
            .pressable(KairosTheme.shapes.card, subject.color.container, Touch.TONE, onClickLabel = onClickLabel, edge = ink, onClick = onClick)
            .padding(start = 16.dp, top = 14.dp, end = 14.dp, bottom = 14.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Column {
            Text(top, color = ink, style = type.label)
            FittedText(
                subject.symbol,
                type.symbol(44.sp, 52.sp),
                ink,
                Modifier.clearAndSetSemantics {},
                asWritten = true,
            )
        }
        Column(
            Modifier.padding(top = KairosTheme.spacing.betweenCards),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                subject.name,
                color = KairosTheme.colors.onSubject,
                asWritten = true,
                style = type.support.copy(fontWeight = FontWeight.SemiBold, lineHeight = 19.sp),
            )
            foot?.let { Text(it, color = ink, asWritten = it == subject.teacher, style = type.label.copy(fontWeight = FontWeight.Normal)) }
        }
    }
}

private fun previewSubject(color: SubjectColor) =
    Subject(name = "Bases de datos", symbol = "Bd", color = color, teacher = "Mtra. Elena Ríos")

@Preview
@Composable
private fun SubjectCardPreview() = KairosTheme {
    Column(verticalArrangement = Arrangement.spacedBy(KairosTheme.spacing.betweenCards)) {
        SubjectColor.entries.forEach { SubjectCard(previewSubject(it), "9:00 a 11:00", Modifier.width(320.dp)) }
    }
}

@Preview
@Composable
private fun SubjectCellPreview() = KairosTheme {
    Column(verticalArrangement = Arrangement.spacedBy(KairosTheme.spacing.betweenCards)) {
        SubjectColor.entries.forEach { SubjectCell(previewSubject(it), "9:00 a 11:00", Modifier.width(186.dp)) }
    }
}
