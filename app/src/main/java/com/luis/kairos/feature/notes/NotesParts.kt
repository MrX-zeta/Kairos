package com.luis.kairos.feature.notes

import android.content.ActivityNotFoundException
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.OpenMultipleDocuments
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.luis.kairos.R
import com.luis.kairos.core.data.Subject
import com.luis.kairos.core.designsystem.KairosButton
import com.luis.kairos.core.designsystem.KairosTheme
import com.luis.kairos.core.designsystem.Text
import com.luis.kairos.core.designsystem.Touch
import com.luis.kairos.core.designsystem.container
import com.luis.kairos.core.designsystem.elevated
import com.luis.kairos.core.designsystem.ink
import com.luis.kairos.core.designsystem.onSubject
import com.luis.kairos.core.designsystem.pressable
import com.luis.kairos.core.designsystem.primaryText
import com.luis.kairos.core.notes.PICKER_TYPES

/** El selector de archivos del teléfono. [onFiles] recibe lo elegido, si se eligió algo. */
@Composable
internal fun rememberFilePicker(onFiles: (List<Uri>) -> Unit, onNotice: (String) -> Unit): () -> Unit {
    val resources = LocalResources.current
    val picker = rememberLauncherForActivityResult(OpenMultipleDocuments()) { if (it.isNotEmpty()) onFiles(it) }
    return {
        try {
            picker.launch(PICKER_TYPES)
        } catch (_: ActivityNotFoundException) {
            onNotice(resources.getString(R.string.notes_no_app))
        }
    }
}

/** De qué materia es. [onClick] la abre o, con la flecha de [icon], la cambia. */
@Composable
internal fun SubjectBar(subject: Subject, detail: String?, onClickLabel: String? = null, @DrawableRes icon: Int? = null, onClick: (() -> Unit)? = null) {
    val ink = subject.color.ink
    val type = KairosTheme.type
    Row(
        Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {}
            .pressable(KairosTheme.shapes.card, subject.color.container, Touch.TONE, onClickLabel = onClickLabel, edge = ink, onClick = onClick)
            .padding(KairosTheme.spacing.screenMargin),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // El símbolo repite el nombre: TalkBack no lo lee.
        Text(subject.symbol, Modifier.clearAndSetSemantics {}, color = ink, softWrap = false, asWritten = true, style = type.symbol)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(subject.name, color = KairosTheme.colors.onSubject, asWritten = true, style = type.title)
            if (detail != null) Text(detail, color = ink, style = type.data)
        }
        if (icon != null) Icon(painterResource(icon), contentDescription = null, Modifier.size(20.dp), tint = ink)
    }
}

/** Cámara, archivo y «Preparar repaso». */
@Composable
internal fun NotesActions(onCamera: () -> Unit, onChooseFile: () -> Unit, onPrepare: () -> Unit, modifier: Modifier = Modifier) {
    val gap = Arrangement.spacedBy(KairosTheme.spacing.betweenCards)
    val prepare = stringResource(R.string.study_title)
    Column(modifier, verticalArrangement = gap) {
        // Con letra grande no cabe al lado: partía las palabras.
        val below = KairosTheme.largeFont
        Row(horizontalArrangement = gap) {
            AddButton(R.drawable.ic_camera, stringResource(R.string.notes_take_photo), onCamera)
            AddButton(R.drawable.ic_file, stringResource(R.string.notes_choose_file), onChooseFile)
            if (!below) KairosButton(prepare, onPrepare, Modifier.weight(1f))
        }
        if (below) KairosButton(prepare, onPrepare)
    }
}

@Composable
private fun AddButton(@DrawableRes icon: Int, description: String, onClick: () -> Unit) {
    val colors = KairosTheme.colors
    Box(
        Modifier
            .size(64.dp)
            .pressable(KairosTheme.shapes.card, colors.surfaceContainerHigh, Touch.SHRINK, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(icon), contentDescription = null, Modifier.size(22.dp), tint = colors.onSurface)
    }
}

/** Dice con qué empezar cuando todavía no hay nada. */
@Composable
internal fun Invitation(@DrawableRes icon: Int, title: String, text: String? = null, action: @Composable () -> Unit = {}) {
    val colors = KairosTheme.colors
    Column(
        Modifier
            .fillMaxWidth()
            .elevated(KairosTheme.shapes.card, colors.surface)
            .padding(horizontal = 24.dp, vertical = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(56.dp)
                .background(colors.surfaceContainerHigh, KairosTheme.shapes.group),
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(icon), contentDescription = null, Modifier.size(22.dp), tint = colors.primaryText)
        }
        Text(title, Modifier.semantics { heading() }, color = colors.onSurface, textAlign = TextAlign.Center, style = KairosTheme.type.dialogTitle)
        if (text != null) Text(text, color = colors.onSurfaceVariant, textAlign = TextAlign.Center, style = KairosTheme.type.body)
        action()
    }
}
