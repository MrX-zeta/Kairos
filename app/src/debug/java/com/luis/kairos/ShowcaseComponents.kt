package com.luis.kairos

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.luis.kairos.core.data.AppStyle
import com.luis.kairos.core.data.Phase
import com.luis.kairos.core.data.Subject
import com.luis.kairos.core.data.SubjectColor
import com.luis.kairos.core.designsystem.CesiumClock
import com.luis.kairos.core.designsystem.KairosButton
import com.luis.kairos.core.designsystem.KairosClock
import com.luis.kairos.core.designsystem.KairosDayChips
import com.luis.kairos.core.designsystem.KairosPickerField
import com.luis.kairos.core.designsystem.KairosSearchField
import com.luis.kairos.core.designsystem.KairosSearchSuggestions
import com.luis.kairos.core.designsystem.KairosSwipeRow
import com.luis.kairos.core.designsystem.KairosSwitch
import com.luis.kairos.core.designsystem.KairosSwitchRow
import com.luis.kairos.core.designsystem.KairosTextField
import com.luis.kairos.core.designsystem.KairosTheme
import com.luis.kairos.core.designsystem.PriorityCard
import com.luis.kairos.core.designsystem.PriorityLevel
import com.luis.kairos.core.designsystem.SearchSuggestion
import com.luis.kairos.core.designsystem.SessionAction
import com.luis.kairos.core.designsystem.SessionButton
import com.luis.kairos.core.designsystem.SubjectCard
import com.luis.kairos.core.designsystem.SubjectCell
import java.time.DayOfWeek
import kotlinx.coroutines.delay

/** Inicio como en Figma: arranca en 18:24 de 25, corre de verdad y los botones cambian la fase. */
@Composable
internal fun ClockShowcase() {
    var resting by remember { mutableStateOf(false) }
    var paused by remember { mutableStateOf(false) }
    var remaining by remember { mutableLongStateOf(1_104_000) }
    LaunchedEffect(paused) {
        while (!paused) {
            delay(1_000)
            remaining -= 1_000
        }
    }
    val total = if (resting) 300_000L else 1_500_000L
    val phase = if (resting) Phase.SHORT_BREAK else Phase.FOCUS
    val label = if (paused) "En pausa" else if (resting) "Descanso" else "Concentración"
    val detail = if (resting) "Terminaste la sesión 2" else "Sesión 2 de 4"
    val next = if (resting) "Después, sesión 3 de 4" else "Después, descanso de 5 minutos"
    val size = Modifier
        .fillMaxWidth()
        .heightIn(min = 489.dp)
    val gap = Arrangement.spacedBy(KairosTheme.spacing.betweenCards)
    Column(verticalArrangement = gap) {
        if (KairosTheme.style == AppStyle.KAIROS) {
            KairosClock(
                phase,
                paused,
                { remaining },
                total,
                session = 2,
                label,
                detail,
                next,
                size,
            )
        } else {
            CesiumClock(phase, paused, { remaining }, total, label, if (resting) "5 min" else "2 de 4", detail, next, size)
        }
        Row(horizontalArrangement = gap) {
            SessionButton(
                if (paused) SessionAction.RESUME else SessionAction.PAUSE,
                { paused = !paused },
                Modifier.weight(1f),
            )
            SessionButton(
                if (resting) SessionAction.FOCUS else SessionAction.BREAK,
                {
                    resting = !resting
                    remaining = if (resting) 220_000 else 1_104_000
                },
                Modifier.weight(1f),
            )
        }
        Row(horizontalArrangement = gap) {
            PriorityCard("Da", "Datos", 12, "5.0 h", PriorityLevel.NOW, Modifier.weight(1f))
            PriorityCard("Re", "Redes", 8, "6 días", PriorityLevel.HIGH, Modifier.weight(1f), onClick = {})
            PriorityCard("Ca", "Cálculo", 9, "15 días", PriorityLevel.MEDIUM, Modifier.weight(1f), onClick = {})
        }
        Row(horizontalArrangement = gap) {
            PriorityCard("Et", "Ética", 1, "0.4 h", PriorityLevel.NORMAL, Modifier.weight(1f), onClick = {})
            PriorityCard("IA", "Programación para IA", 3, "1.3 h", PriorityLevel.NORMAL, Modifier.weight(2f), onClick = {})
        }
    }
}

@Composable
internal fun CardShowcase() {
    val gap = Arrangement.spacedBy(KairosTheme.spacing.betweenCards)
    Column(verticalArrangement = gap) {
        SubjectColor.entries.chunked(2).forEach { pair ->
            Row(horizontalArrangement = gap) {
                pair.forEach { SubjectCell(sample(it), "9:00 a 11:00", Modifier.weight(1f), onClick = {}) }
            }
        }
        SubjectColor.entries.forEach { SubjectCard(sample(it), "Lun y mié, 9:00 a 11:00", Modifier.fillMaxWidth()) }
    }
}

private fun sample(color: SubjectColor) =
    Subject(name = "Bases de datos", symbol = "Bd", color = color, teacher = "Mtra. Elena Ríos")

@Composable
internal fun ControlShowcase(onDialog: () -> Unit, onSnackbar: () -> Unit) {
    var name by remember { mutableStateOf("Administración de servidores") }
    var query by remember { mutableStateOf("ser") }
    var days by remember { mutableStateOf(setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY)) }
    var on by remember { mutableStateOf(true) }
    val colors = KairosTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(KairosTheme.spacing.screenMargin)) {
        KairosSwipeRow(colors.tertiary, {}, onSnackbar, onDialog) {
            Text("Desliza a la izquierda", color = colors.onTertiary, style = KairosTheme.type.body)
        }
        KairosTextField("Nombre", name, { name = it })
        KairosTextField("Con error", "", {}, error = "Escribe el nombre de la materia")
        KairosDayChips(days, { days = if (it in days) days - it else days + it })
        KairosDayChips(setOf(DayOfWeek.WEDNESDAY), {}, single = true)
        Row(horizontalArrangement = Arrangement.spacedBy(KairosTheme.spacing.betweenCards)) {
            KairosPickerField("Empieza", "7:00", R.drawable.ic_clock, {}, Modifier.weight(1f))
            KairosPickerField("Termina", "9:00", R.drawable.ic_clock, {}, Modifier.weight(1f))
        }
        KairosSwitchRow("Avisar una semana antes", on, { on = it })
        KairosSwitch(!on, { on = !it })
        KairosSearchField(query, { query = it }, {})
        KairosSearchSuggestions(
            query,
            listOf(
                SearchSuggestion(R.drawable.ic_book, "Administración de servidores", "Materia"),
                SearchSuggestion(R.drawable.ic_calendar, "Examen de Administración de servidores", "Lunes 18 ene"),
            ),
            {},
        )
        KairosButton("Abrir diálogo", onDialog)
        KairosButton("Mostrar aviso", onSnackbar)
    }
}
