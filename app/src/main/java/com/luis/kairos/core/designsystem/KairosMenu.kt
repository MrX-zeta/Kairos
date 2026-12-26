package com.luis.kairos.core.designsystem

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.luis.kairos.core.data.AppStyle

/** Opciones que salen de lo que se tocó. */
@Composable
fun KairosMenu(open: Boolean, onDismiss: () -> Unit, modifier: Modifier = Modifier, options: @Composable ColumnScope.() -> Unit) = DropdownMenu(
    open,
    onDismiss,
    modifier,
    shape = KairosTheme.shapes.group,
    containerColor = KairosTheme.colors.surfaceContainerHigh,
    border = if (KairosTheme.style == AppStyle.TERMINAL) BorderStroke(FocusBorder, edge) else null,
    content = options,
)

@Composable
fun KairosMenuItem(text: String, onClick: () -> Unit, asWritten: Boolean = false, icon: @Composable () -> Unit) = DropdownMenuItem(
    text = { Text(text, color = KairosTheme.colors.onSurface, asWritten = asWritten, style = KairosTheme.type.body) },
    onClick = onClick,
    leadingIcon = icon,
)
