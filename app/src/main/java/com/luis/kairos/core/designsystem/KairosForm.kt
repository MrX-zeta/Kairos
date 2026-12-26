package com.luis.kairos.core.designsystem

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorProducer
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luis.kairos.R
import com.luis.kairos.core.data.AppStyle
import com.luis.kairos.core.data.textLocale
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale

internal val FocusBorder = 2.dp

/** Campo de una línea. Con [error], el borde cambia y el mensaje dice qué corregir. */
@Composable
fun KairosTextField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    error: String? = null,
    placeholder: String = "",
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
) {
    val colors = KairosTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    BasicTextField(
        value,
        onValueChange,
        modifier.semantics { error?.let { error(it) } },
        textStyle = KairosTheme.type.body.copy(color = colors.onSurface, fontWeight = FontWeight.Medium),
        keyboardOptions = keyboardOptions,
        singleLine = true,
        interactionSource = interaction,
        cursorBrush = SolidColor(colors.primary),
        // La etiqueta va dentro del campo para que TalkBack lea ambos juntos.
        decorationBox = { field ->
            FieldFrame(label, error, focused) {
                Box(Modifier.weight(1f)) {
                    if (value.isEmpty()) Placeholder(placeholder)
                    field()
                }
            }
        },
    )
}

/**
 * Campo que crece con lo escrito, sin tope de renglones. Quien se desplaza es la pantalla, y el cursor queda a la vista.
 * Lo que no cabe en [limit] no borra lo que ya había. Con [heading], la etiqueta es el título de su parte.
 */
@Composable
fun KairosTextArea(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    limit: Int,
    modifier: Modifier = Modifier,
    /** Frases que guían, una por renglón. TalkBack no las lee: ya dice la etiqueta. */
    hints: List<String> = emptyList(),
    heading: Boolean = false,
    minHeight: Dp = 130.dp,
) {
    val colors = KairosTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    var full by remember { mutableStateOf(false) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        BasicTextField(
            value,
            {
                full = it.length > limit
                onValueChange(value.fit(it, limit))
            },
            textStyle = KairosTheme.type.body.copy(color = colors.onSurface, lineHeight = 24.sp),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            interactionSource = interaction,
            cursorBrush = SolidColor(colors.primary),
            decorationBox = { field ->
                FieldFrame(label, error = null, focused, minHeight = minHeight, heading = heading) {
                    Box(Modifier.weight(1f).align(Alignment.Top)) {
                        if (value.isEmpty()) {
                            Column(Modifier.clearAndSetSemantics {}, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                hints.forEach { Placeholder(it, lineHeight = 24.sp) }
                            }
                        }
                        field()
                    }
                }
            },
        )
        if (full) FieldError(stringResource(R.string.form_text_full, limit))
    }
}

/** [new] recortado a [limit]: se corta lo que se agregó, también en medio, y no lo que ya estaba. */
internal fun String.fit(new: String, limit: Int): String {
    if (new.length <= limit) return new
    val before = commonPrefixWith(new).length
    val after = drop(before).commonSuffixWith(new.drop(before)).length
    return new.dropLast(after).take(limit - after) + new.takeLast(after)
}

@Composable
private fun Placeholder(text: String, modifier: Modifier = Modifier, lineHeight: TextUnit = TextUnit.Unspecified) =
    Text(text, modifier, color = KairosTheme.colors.onSurfaceVariant, lineHeight = lineHeight, style = KairosTheme.type.body)

/**
 * Campo que no se escribe: al tocarlo abre su selector, como el de hora.
 * Sin [icon] cabe en media fila. Con [showError] apagado, quien lo usa escribe el error.
 */
@Composable
fun KairosPickerField(
    label: String,
    value: String,
    @DrawableRes icon: Int?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    error: String? = null,
    placeholder: String = "",
    showError: Boolean = true,
) {
    val colors = KairosTheme.colors
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier
            .clickable(interaction, indication = null, role = Role.Button, onClick = onClick)
            .semantics { error?.let { error(it) } },
    ) {
        // Se toca todo el campo, pero el tono cambia solo en la entrada.
        val tone = Modifier
            .clip(KairosTheme.shapes.control)
            .indication(interaction, toneIndication())
        FieldFrame(label, error, focused = false, tone, showError) {
            if (value.isEmpty()) {
                Placeholder(placeholder, Modifier.weight(1f))
            } else {
                Text(
                    value,
                    Modifier.weight(1f),
                    color = colors.onSurface,
                    asWritten = true,
                    style = KairosTheme.type.body.copy(fontWeight = FontWeight.Medium),
                )
            }
            if (icon != null) Icon(painterResource(icon), contentDescription = null, Modifier.size(18.dp), tint = colors.onSurfaceVariant)
        }
    }
}

/** Etiqueta, entrada y error. [modifier] va en la entrada. */
@Composable
private fun FieldFrame(
    label: String,
    error: String?,
    focused: Boolean,
    modifier: Modifier = Modifier,
    showError: Boolean = true,
    minHeight: Dp = 54.dp,
    heading: Boolean = false,
    entry: @Composable RowScope.() -> Unit,
) {
    val colors = KairosTheme.colors
    val shape = KairosTheme.shapes.control
    val border = when {
        error != null -> colors.error
        focused -> colors.primary
        else -> edge
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (heading) {
            Text(label, color = colors.onSurface, style = KairosTheme.type.body.copy(fontWeight = FontWeight.SemiBold))
        } else {
            Text(label, color = colors.onSurfaceVariant, style = KairosTheme.type.data)
        }
        Row(
            modifier
                .fillMaxWidth()
                .heightIn(min = minHeight)
                .background(colors.surface, shape)
                .border(FocusBorder, border, shape)
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(KairosTheme.spacing.betweenCards),
            verticalAlignment = Alignment.CenterVertically,
            content = entry,
        )
        if (error != null && showError) FieldError(error)
    }
}

/** Aparece al guardar, lejos del foco: TalkBack lo dice solo. */
@Composable
internal fun FieldError(text: String, modifier: Modifier = Modifier, names: List<String> = emptyList()) = Text(
    text,
    modifier.semantics { liveRegion = LiveRegionMode.Polite },
    color = KairosTheme.colors.onSurface,
    names = names,
    style = KairosTheme.type.label,
)

/** Lunes a viernes. Con [single] se elige uno, como en el horario; si no, los que hagan falta. */
@Composable
fun KairosDayChips(
    selected: Set<DayOfWeek>,
    onClick: (DayOfWeek) -> Unit,
    modifier: Modifier = Modifier,
    single: Boolean = false,
) {
    val colors = KairosTheme.colors
    val locale = LocalResources.current.textLocale
    val days = DayOfWeek.entries.take(5)
    val gap = KairosTheme.spacing.betweenCards
    val shape = KairosTheme.shapes.control
    val position = rememberIndicator(if (single) days.indexOf(selected.single()) else 0)
    Row(
        modifier
            .fillMaxWidth()
            .then(
                if (single) {
                    Modifier
                        .indicator(position, days.size, gap, shape, colors.primary, slot = colors.surface)
                        .selectableGroup()
                } else {
                    Modifier
                },
            ),
        horizontalArrangement = Arrangement.spacedBy(gap),
    ) {
        days.forEachIndexed { index, day ->
            val chosen = day in selected
            val fullName = day.getDisplayName(TextStyle.FULL_STANDALONE, locale)
            Box(
                Modifier
                    .weight(1f)
                    .heightIn(min = KairosTheme.spacing.minTouch)
                    .clip(shape)
                    .then(
                        if (single) {
                            Modifier.selectable(chosen, role = Role.RadioButton) { onClick(day) }
                        } else {
                            Modifier
                                .panel(shape, if (chosen) colors.primary else colors.surface)
                                .toggleable(chosen, role = Role.Checkbox) { onClick(day) }
                        },
                    )
                    .semantics { contentDescription = fullName }
                    .padding(horizontal = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                FittedText(
                    day.shortName(locale).replaceFirstChar { it.titlecase(locale) },
                    KairosTheme.type.support.copy(fontWeight = FontWeight.SemiBold),
                    if (single) {
                        position.tint(index, colors.onPrimary, colors.onSurfaceVariant)
                    } else {
                        ColorProducer { if (chosen) colors.onPrimary else colors.onSurfaceVariant }
                    },
                    Modifier.clearAndSetSemantics {},
                )
            }
        }
    }
}

/** Algunas versiones de Android abrevian con punto. */
internal fun DayOfWeek.shortName(locale: Locale): String =
    getDisplayName(TextStyle.SHORT_STANDALONE, locale).removeSuffix(".")

/** Pestañas dentro de una pantalla. */
@Composable
fun KairosSegmented(
    options: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    role: Role = Role.Tab,
) {
    val colors = KairosTheme.colors
    val position = rememberIndicator(selected)
    val ink = if (KairosTheme.style == AppStyle.TERMINAL) colors.onPrimary else colors.onSurface
    Row(
        modifier
            .fillMaxWidth()
            .panel(KairosTheme.shapes.group, colors.surface)
            .padding(4.dp)
            .indicator(position, options.size, 4.dp, KairosTheme.shapes.tab, colors.surfaceContainerHigh)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEachIndexed { index, option ->
            val chosen = index == selected
            Box(
                Modifier
                    .weight(1f)
                    .heightIn(min = 44.dp)
                    .clip(KairosTheme.shapes.tab)
                    .selectable(chosen, role = role) { onSelect(index) }
                    .padding(horizontal = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                FittedText(
                    option,
                    KairosTheme.type.support.copy(fontWeight = if (chosen) FontWeight.SemiBold else FontWeight.Medium),
                    position.tint(index, ink, colors.onSurfaceVariant),
                )
            }
        }
    }
}

/**
 * El botón principal de un formulario. Sin [ready] se ve apagado, pero al tocarlo dice qué falta.
 * Con [working], la carátula ocupa el lugar del texto y el botón no cambia de tamaño.
 */
@Composable
fun KairosButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    ready: Boolean = true,
    secondary: Boolean = false,
    working: Boolean = false,
) {
    val colors = KairosTheme.colors
    val wait = stringResource(R.string.classroom_wait)
    Box(
        modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .pressable(
                KairosTheme.shapes.card,
                when {
                    secondary -> colors.surface
                    ready -> colors.primary
                    else -> colors.surfaceContainerHigh
                },
                Touch.SHRINK,
                onClick = onClick,
            )
            .semantics { if (working) stateDescription = wait }
            .padding(KairosTheme.spacing.screenMargin),
        contentAlignment = Alignment.Center,
    ) {
        if (working) KairosLoader(Modifier.size(32.dp))
        Text(
            text,
            Modifier.alpha(if (working) 0f else 1f),
            color = when {
                secondary -> colors.onSurface
                ready -> colors.onPrimary
                else -> colors.onSurfaceVariant
            },
            textAlign = TextAlign.Center,
            style = KairosTheme.type.button,
        )
    }
}

/** Acción secundaria que solo lleva su texto. */
@Composable
fun KairosTextButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = KairosTheme.colors.onSurface,
    /** Para TalkBack, si el texto solo no dice sobre qué actúa. */
    description: String = text,
) {
    Box(
        modifier
            .heightIn(min = KairosTheme.spacing.minTouch)
            .pressable(KairosTheme.shapes.control, Color.Transparent, Touch.RIPPLE, flat = true, onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, Modifier.semantics { contentDescription = description }, color = color, textAlign = TextAlign.Center, style = KairosTheme.type.support.copy(fontWeight = FontWeight.SemiBold))
    }
}

/** El interruptor de Material con los colores de Kairos; en Terminal, uno cuadrado que mide lo mismo. Lo mueve su fila. */
@Composable
private fun KairosSwitch(checked: Boolean) {
    val colors = KairosTheme.colors
    if (KairosTheme.style == AppStyle.TERMINAL) {
        val on = rememberIndicator(if (checked) 1 else 0)
        Box(
            Modifier
                .size(52.dp, 32.dp)
                .panel(KairosTheme.shapes.circle, if (checked) colors.primary else colors.surface)
                .drawBehind {
                    val thumb = Size(24.dp.toPx(), 24.dp.toPx())
                    val margin = (size.height - thumb.height) / 2
                    drawRect(if (checked) colors.onPrimary else colors.onSurfaceVariant, Offset(margin + (size.width - 2 * margin - thumb.width) * on.value, margin), thumb)
                },
        )
        return
    }
    Switch(
        checked,
        onCheckedChange = null,
        // Con contenido, la perilla mide 24 dp también apagada.
        thumbContent = { Spacer(Modifier.size(SwitchDefaults.IconSize)) },
        colors = SwitchDefaults.colors(
            checkedThumbColor = colors.onPrimary,
            checkedTrackColor = colors.primary,
            uncheckedThumbColor = colors.onSurfaceVariant,
            uncheckedTrackColor = colors.surfaceContainerHigh,
            uncheckedBorderColor = Color.Transparent,
        ),
    )
}

/** Fila completa que se toca para encender o apagar. En Ajustes lleva un [icon]; con [note], una aclaración debajo. */
@Composable
fun KairosSwitchRow(
    text: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    @DrawableRes icon: Int? = null,
    note: String? = null,
) {
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = if (icon == null) 54.dp else 60.dp)
            .toggleable(checked, role = Role.Switch, onValueChange = onCheckedChange),
        horizontalArrangement = Arrangement.spacedBy(KairosTheme.spacing.betweenCards),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(
                painterResource(icon),
                contentDescription = null,
                Modifier
                    .padding(end = 6.dp)
                    .size(22.dp),
                tint = KairosTheme.colors.onSurfaceVariant,
            )
        }
        Column(
            Modifier
                .weight(1f)
                .padding(vertical = 8.dp),
        ) {
            Text(text, color = KairosTheme.colors.onSurface, style = KairosTheme.type.body.copy(fontWeight = FontWeight.Medium))
            if (note != null) Text(note, color = KairosTheme.colors.onSurfaceVariant, style = KairosTheme.type.label)
        }
        KairosSwitch(checked)
    }
}

@Preview
@Composable
private fun KairosFormPreview() = KairosTheme {
    Column(verticalArrangement = Arrangement.spacedBy(KairosTheme.spacing.screenMargin)) {
        KairosSegmented(listOf("Horario", "Materias", "Exámenes"), 0, {})
        KairosTextField("Nombre", "Administración de servidores", {})
        KairosTextField("Profesor", "", {}, error = "Escribe un nombre", placeholder = "Opcional")
        KairosDayChips(setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY), {})
        KairosPickerField("Empieza", "7:00", R.drawable.ic_clock, {})
        KairosSwitchRow("Avisar una semana antes", true, {})
        KairosSwitchRow("Avisar un día antes", false, {})
        KairosPickerField("Termina", "", R.drawable.ic_clock, {}, placeholder = "Hora")
        KairosButton("Guardar materia", {})
        KairosButton("Guardar materia", {}, ready = false)
    }
}
