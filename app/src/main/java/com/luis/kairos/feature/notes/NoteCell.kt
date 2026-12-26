package com.luis.kairos.feature.notes

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luis.kairos.R
import com.luis.kairos.core.data.NoteType
import com.luis.kairos.core.designsystem.KairosTheme
import com.luis.kairos.core.designsystem.Text
import com.luis.kairos.core.designsystem.Touch
import com.luis.kairos.core.designsystem.pressable
import com.luis.kairos.core.designsystem.primaryText
import com.luis.kairos.core.notes.NoteFiles

/** 121 × 150 dp en Figma. */
internal const val CELL_RATIO = 121f / 150f

/** Lo que cabe a lo ancho. */
@Composable
internal fun noteColumns(): Int = if (KairosTheme.largeFont) 2 else 3

/** La foto recortada a su celda. Sin [onClick] solo se ve. */
@Composable
internal fun PhotoCell(
    file: String,
    files: NoteFiles?,
    description: String,
    modifier: Modifier = Modifier,
    onLongClickLabel: String? = null,
    onLongClick: (() -> Unit)? = null,
    onClick: (() -> Unit)? = null,
) {
    // La que ya se leyó sale en el primer cuadro.
    val bitmap by produceState<Bitmap?>(files?.cachedThumbnail(file), file) { value = files?.thumbnail(file) }
    Box(
        modifier
            .aspectRatio(CELL_RATIO)
            // La foto no es un botón con fondo: en Terminal no lleva borde ni sombra.
            .background(KairosTheme.colors.surface, KairosTheme.shapes.tab)
            .pressable(
                KairosTheme.shapes.tab,
                Color.Transparent,
                Touch.RIPPLE,
                flat = true,
                onLongClickLabel = onLongClickLabel,
                onLongClick = onLongClick,
                onClick = onClick,
            )
            .semantics { contentDescription = description },
    ) {
        bitmap?.let {
            Image(it.asImageBitmap(), contentDescription = null, Modifier.fillMaxSize().clip(KairosTheme.shapes.tab), contentScale = ContentScale.Crop)
        }
    }
}

/** Un documento se ve por su tipo y su nombre, si lo tiene. */
@Composable
internal fun FileCell(
    type: NoteType,
    name: String?,
    modifier: Modifier = Modifier,
    onLongClickLabel: String? = null,
    onLongClick: (() -> Unit)? = null,
    onClick: (() -> Unit)? = null,
) {
    val colors = KairosTheme.colors
    Column(
        modifier
            .aspectRatio(CELL_RATIO)
            .pressable(
                KairosTheme.shapes.tab,
                colors.surfaceContainerHigh,
                Touch.TONE,
                onLongClickLabel = onLongClickLabel,
                onLongClick = onLongClick,
                onClick = onClick,
            )
            .padding(12.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(type.name, color = colors.primaryText, maxLines = 1, asWritten = true, style = KairosTheme.type.symbol(28.sp, 32.sp))
        Text(name ?: stringResource(R.string.notes_unnamed), color = colors.onSurface, overflow = TextOverflow.Ellipsis, maxLines = 3, asWritten = name != null, style = KairosTheme.type.data.copy(lineHeight = 18.sp))
    }
}

/** «Unidad 2.pdf». Una foto que llegó con nombre ya trae su tipo. */
@Composable
internal fun fileName(name: String?, type: NoteType): String =
    (name ?: stringResource(R.string.notes_unnamed)).let { if (type == NoteType.PHOTO) it else "$it.${type.name.lowercase()}" }
