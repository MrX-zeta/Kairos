package com.luis.kairos.feature.notes

import android.graphics.Bitmap
import androidx.compose.animation.core.animate
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.luis.kairos.R
import com.luis.kairos.core.designsystem.KairosIconButton
import com.luis.kairos.core.designsystem.KairosLoader
import com.luis.kairos.core.designsystem.KairosMotion
import com.luis.kairos.core.designsystem.KairosSubscreenHeader
import com.luis.kairos.core.designsystem.KairosTheme
import com.luis.kairos.core.designsystem.Text
import com.luis.kairos.core.designsystem.dayText
import com.luis.kairos.core.notes.NoteFiles
import java.time.LocalDate
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private const val MAX_ZOOM = 6f
private const val DOUBLE_TAP_ZOOM = 2.5f

/** Una foto completa. Se acerca con dos dedos o con dos toques. */
@Composable
fun PhotoScreen(viewModel: PhotoViewModel, files: NoteFiles, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val current by viewModel.uiState.collectAsStateWithLifecycle()
    val note = current?.note
    val gone = current != null && note == null
    LaunchedEffect(gone) { if (gone) onBack() }
    if (note == null) return
    var deleting by rememberSaveable { mutableStateOf(false) }
    // La reducida ya se leyó en Apuntes: se ve mientras llega la completa.
    val photo by produceState(files.cachedThumbnail(note.file), note.file) { value = files.photo(note.file) ?: value }
    val title = dayText(note.date, LocalDate.now())
    Column(modifier.fillMaxSize()) {
        KairosSubscreenHeader(title, onBack, back = true) {
            KairosIconButton(R.drawable.ic_trash, stringResource(R.string.swipe_delete), { deleting = true }, size = 22.dp)
        }
        Box(Modifier.weight(1f).fillMaxSize(), contentAlignment = Alignment.Center) {
            photo?.let { ZoomablePhoto(it, stringResource(R.string.notes_photo_of, title)) } ?: KairosLoader(Modifier.size(48.dp))
        }
    }
    if (deleting) DeleteDialog(onConfirm = { deleting = false; viewModel.delete() }, onDismiss = { deleting = false })
}

@Composable
private fun ZoomablePhoto(photo: Bitmap, description: String) {
    var view by remember { mutableStateOf(Zoom()) }
    val scope = rememberCoroutineScope()
    var moving by remember { mutableStateOf<Job?>(null) }
    val content = Size(photo.width.toFloat(), photo.height.toFloat())
    Image(
        photo.asImageBitmap(),
        description,
        Modifier
            .fillMaxSize()
            .clipToBounds()
            .pointerInput(content) {
                detectTransformGestures { centroid, pan, zoom, _ ->
                    moving?.cancel()
                    view = view.moved(centroid, pan, zoom, size.toSize(), content)
                }
            }
            .pointerInput(content) {
                detectTapGestures(
                    onDoubleTap = { tap ->
                        val from = view
                        val to = if (from.scale > 1f) Zoom() else from.moved(tap, Offset.Zero, DOUBLE_TAP_ZOOM, size.toSize(), content)
                        moving?.cancel()
                        moving = scope.launch {
                            animate(0f, 1f, animationSpec = KairosMotion.travel()) { step, _ ->
                                view = Zoom(from.scale + (to.scale - from.scale) * step, from.offset + (to.offset - from.offset) * step)
                            }
                        }
                    },
                )
            }
            .graphicsLayer {
                scaleX = view.scale
                scaleY = view.scale
                translationX = view.offset.x
                translationY = view.offset.y
            },
        contentScale = ContentScale.Fit,
    )
}

/** Cuánto se acercó la foto y cuánto se movió desde el centro, en píxeles. */
internal data class Zoom(val scale: Float = 1f, val offset: Offset = Offset.Zero) {
    /** El punto bajo los dedos se queda bajo los dedos, y la foto nunca deja ver un hueco que no tenía. */
    fun moved(centroid: Offset, pan: Offset, zoom: Float, screen: Size, content: Size): Zoom {
        val new = (scale * zoom).coerceIn(1f, MAX_ZOOM)
        val point = centroid - screen.center
        val free = point - (point - offset) * (new / scale) + pan
        val fit = minOf(screen.width / content.width, screen.height / content.height) * new
        val x = ((content.width * fit - screen.width) / 2).coerceAtLeast(0f)
        val y = ((content.height * fit - screen.height) / 2).coerceAtLeast(0f)
        return Zoom(new, Offset(free.x.coerceIn(-x, x), free.y.coerceIn(-y, y)))
    }
}
