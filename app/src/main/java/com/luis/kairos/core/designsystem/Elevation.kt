package com.luis.kairos.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.draw.innerShadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp

/** Elevación por luz: sombra negra, relleno y un filo superior tenue. */
@Composable
fun Modifier.elevated(shape: Shape, color: Color): Modifier = this
    .dropShadow(shape, Shadow(radius = 20.dp, color = KairosTheme.colors.shadow, offset = DpOffset(0.dp, 8.dp)))
    .background(color, shape)
    .innerShadow(shape, Shadow(radius = 0.dp, color = KairosTheme.colors.edge, offset = DpOffset(0.dp, 1.dp)))
