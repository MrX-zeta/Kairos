package com.luis.kairos.feature.settings

import androidx.activity.compose.LocalActivity
import androidx.annotation.StringRes
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.luis.kairos.R
import com.luis.kairos.core.data.AppLanguage
import com.luis.kairos.core.data.language
import com.luis.kairos.core.data.setAppLanguage
import com.luis.kairos.core.designsystem.FocusBorder
import com.luis.kairos.core.designsystem.KairosTheme

@Composable
fun LanguageScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    val activity = LocalActivity.current
    LanguageScreen(LocalResources.current.language, { activity?.setAppLanguage(it) }, onBack, modifier)
}

@Composable
internal fun LanguageScreen(selected: AppLanguage, onSelect: (AppLanguage) -> Unit, onBack: () -> Unit, modifier: Modifier = Modifier) {
    Subscreen(stringResource(R.string.language), onBack, modifier) {
        Card(RowsPadding, Modifier.selectableGroup()) {
            AppLanguage.entries.forEach { language ->
                if (language.ordinal > 0) Line()
                LanguageRow(language, language == selected) { if (language != selected) onSelect(language) }
            }
        }
    }
}

/** El nombre en su propio idioma y, debajo, en el de la app. */
@Composable
private fun LanguageRow(language: AppLanguage, selected: Boolean, onClick: () -> Unit) {
    val colors = KairosTheme.colors
    val type = KairosTheme.type
    val own = stringResource(language.ownName)
    val translated = stringResource(language.label)
    Row(
        Modifier
            .fillMaxWidth()
            .selectable(selected, role = Role.RadioButton, onClick = onClick)
            .heightIn(min = 72.dp)
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(own, color = colors.onSurface, style = type.title)
            if (translated != own) {
                Text(translated, color = colors.onSurfaceVariant, style = type.data.copy(fontWeight = FontWeight.Normal))
            }
        }
        if (selected) {
            ChosenMark()
        } else {
            Spacer(
                Modifier
                    .size(24.dp)
                    .border(FocusBorder, colors.onSurfaceVariant, CircleShape),
            )
        }
    }
}

@get:StringRes
private val AppLanguage.ownName
    get() = when (this) {
        AppLanguage.SPANISH -> R.string.language_own_spanish
        AppLanguage.ENGLISH -> R.string.language_own_english
        AppLanguage.FRENCH -> R.string.language_own_french
        AppLanguage.GERMAN -> R.string.language_own_german
        AppLanguage.CHINESE -> R.string.language_own_chinese
    }

@get:StringRes
private val AppLanguage.label
    get() = when (this) {
        AppLanguage.SPANISH -> R.string.language_spanish
        AppLanguage.ENGLISH -> R.string.language_english
        AppLanguage.FRENCH -> R.string.language_french
        AppLanguage.GERMAN -> R.string.language_german
        AppLanguage.CHINESE -> R.string.language_chinese
    }

/** «Español» en Ajustes. */
@Composable
internal fun languageName() = stringResource(LocalResources.current.language.ownName)

@Preview(widthDp = 412, heightDp = 917)
@Composable
private fun LanguagePreview() = KairosTheme { LanguageScreen(AppLanguage.SPANISH, {}, {}) }
