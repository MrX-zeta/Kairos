package com.luis.kairos.core.designsystem

import android.text.format.DateFormat
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.TimePickerDialog
import androidx.compose.material3.TimePickerDialogDefaults
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.luis.kairos.R
import com.luis.kairos.core.data.textLocale
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/** El reloj de Material con los colores del tema y el formato de 12 o 24 horas del teléfono. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KairosTimeDialog(
    title: String,
    initial: LocalTime,
    onConfirm: (LocalTime) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = KairosTheme.colors
    val state = rememberTimePickerState(initial.hour, initial.minute)
    TimePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton({ onConfirm(LocalTime.of(state.hour, state.minute)) }, shape = KairosTheme.shapes.circle) { Text(stringResource(R.string.time_confirm), color = colors.primaryText) }
        },
        title = {
            Text(
                title,
                Modifier
                    .padding(bottom = 20.dp)
                    .semantics { heading() },
                color = colors.onSurface,
                style = KairosTheme.type.dialogTitle,
            )
        },
        modifier = modifier.border(FocusBorder, edge, KairosTheme.shapes.dialog),
        dismissButton = { TextButton(onDismiss, shape = KairosTheme.shapes.circle) { Text(stringResource(R.string.dialog_cancel), color = colors.primaryText) } },
        shape = KairosTheme.shapes.dialog,
        // Más oscuro que los demás diálogos para que la carátula, en `elevada`, se distinga.
        containerColor = colors.surface,
    ) {
        // Los de Material marcan lo elegido con `elevada`, igual que lo demás.
        val pickerColors = TimePickerDefaults.colors(
            timeSelectorSelectedContainerColor = colors.primaryBlock,
            timeSelectorSelectedContentColor = colors.onPrimary,
            periodSelectorSelectedContainerColor = colors.primaryBlock,
            periodSelectorSelectedContentColor = colors.onPrimary,
        )
        // Donde la carátula no cabe, la hora se escribe.
        if (LocalWindowInfo.current.containerDpSize.height < TimePickerDialogDefaults.MinHeightForTimePicker) {
            TimeInput(state, colors = pickerColors)
        } else {
            TimePicker(state, colors = pickerColors)
        }
    }
}

/** Escribe una hora con el formato del teléfono y el idioma de la app. */
@Composable
fun rememberTimeFormat(): (LocalTime) -> String {
    val locale = LocalResources.current.textLocale
    val is24Hour = DateFormat.is24HourFormat(LocalContext.current)
    return remember(locale, is24Hour) {
        val pattern = DateFormat.getBestDateTimePattern(locale, if (is24Hour) "Hm" else "hm")
        val format = DateTimeFormatter.ofPattern(pattern, locale)
        // Android reciente separa «PM» con un espacio que no deja partir el renglón.
        ({ time -> format.format(time).replace('\u202F', ' ') })
    }
}

@Preview(widthDp = 412, heightDp = 700)
@Composable
private fun KairosTimeDialogPreview() = KairosTheme { KairosTimeDialog("Empieza", LocalTime.of(7, 0), {}, {}) }
