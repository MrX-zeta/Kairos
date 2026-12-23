package com.luis.kairos.core.designsystem

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luis.kairos.R
import java.text.Normalizer

/** Barra del buscador, con volver y borrar. */
@Composable
fun KairosSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = KairosTheme.colors
    val style = KairosTheme.type.title.copy(color = colors.onSurface, fontWeight = FontWeight.Medium)
    val hint = stringResource(R.string.search_hint)
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .background(colors.surface, KairosTheme.shapes.card)
            .border(FocusBorder, colors.primary, KairosTheme.shapes.card)
            .padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onBack) {
            Icon(painterResource(R.drawable.ic_back), stringResource(R.string.search_back), Modifier.size(22.dp), tint = colors.onSurface)
        }
        BasicTextField(
            query,
            onQueryChange,
            Modifier
                .weight(1f)
                .semantics { contentDescription = hint },
            textStyle = style,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            singleLine = true,
            cursorBrush = SolidColor(colors.primary),
            decorationBox = { field ->
                Box {
                    if (query.isEmpty()) {
                        Text(hint, Modifier.clearAndSetSemantics {}, color = colors.onSurfaceVariant, style = style)
                    }
                    field()
                }
            },
        )
        if (query.isNotEmpty()) {
            IconButton({ onQueryChange("") }) {
                Icon(
                    painterResource(R.drawable.ic_close),
                    stringResource(R.string.search_clear),
                    Modifier.size(20.dp),
                    tint = colors.onSurfaceVariant,
                )
            }
        }
    }
}

data class SearchSuggestion(@param:DrawableRes val icon: Int, val title: String, val detail: String)

/** Resultados bajo la barra, con lo que coincide en negrita. [onSelect] recibe su posición. */
@Composable
fun KairosSearchSuggestions(
    query: String,
    suggestions: List<SearchSuggestion>,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = KairosTheme.colors
    val type = KairosTheme.type
    Column(
        modifier
            .fillMaxWidth()
            .elevated(KairosTheme.shapes.card, colors.surface)
            .clip(KairosTheme.shapes.card)
            .padding(vertical = 6.dp),
    ) {
        suggestions.forEachIndexed { index, suggestion ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable { onSelect(index) }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(painterResource(suggestion.icon), contentDescription = null, Modifier.size(20.dp), tint = colors.onSurfaceVariant)
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        highlight(suggestion.title, query),
                        color = colors.onSurface,
                        style = type.body.copy(lineHeight = 22.sp),
                    )
                    Text(
                        suggestion.detail,
                        color = colors.onSurfaceVariant,
                        style = type.data.copy(fontWeight = FontWeight.Normal),
                    )
                }
            }
        }
    }
}

private fun highlight(text: String, query: String): AnnotatedString = buildAnnotatedString {
    append(text)
    matchRange(text, query)?.let { addStyle(SpanStyle(fontWeight = FontWeight.Bold), it.first, it.last + 1) }
}

/** Dónde coincide, sin distinguir acentos ni mayúsculas. */
internal fun matchRange(text: String, query: String): IntRange? {
    val wanted = query.trim().folded()
    if (wanted.isEmpty()) return null
    val start = text.folded().indexOf(wanted)
    return if (start < 0) null else start until start + wanted.length
}

// Letra por letra: así las posiciones del texto sin acentos son las mismas que las del original.
private fun String.folded(): String = Normalizer.normalize(this, Normalizer.Form.NFC)
    .map { Normalizer.normalize(it.toString(), Normalizer.Form.NFD).first().lowercaseChar() }
    .joinToString("")

@Preview
@Composable
private fun KairosSearchFieldPreview() = KairosTheme {
    Column(verticalArrangement = Arrangement.spacedBy(KairosTheme.spacing.screenMargin)) {
        KairosSearchField("ser", {}, {})
        KairosSearchSuggestions(
            "ser",
            listOf(
                SearchSuggestion(R.drawable.ic_book, "Administración de servidores", "Materia"),
                SearchSuggestion(R.drawable.ic_calendar, "Examen de Administración de servidores", "Lunes 18 ene"),
            ),
            {},
        )
    }
}
