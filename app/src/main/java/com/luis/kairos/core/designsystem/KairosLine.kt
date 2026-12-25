package com.luis.kairos.core.designsystem

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.luis.kairos.core.data.AppStyle

/** Una línea de progreso: [part] va de 0 a 1 y se lee al dibujar. En Terminal, `[####··]`; en Linterna, con su punto de luz en la punta. */
@Composable
fun KairosLine(part: () -> Float, modifier: Modifier = Modifier) {
    val colors = KairosTheme.colors
    val style = KairosTheme.style
    if (style == AppStyle.TERMINAL) {
        BoxWithConstraints(modifier) { TerminalBar(part, (maxWidth / BarCell).toInt() - 2, { colors.primaryText }) }
        return
    }
    val track = colors.onSurfaceVariant.copy(alpha = 0.3f)
    val spot = if (colors.isLight) colors.primary else colors.onSurface
    Canvas(modifier.fillMaxWidth().height(4.dp)) {
        val radius = CornerRadius(size.height / 2)
        drawRoundRect(track, cornerRadius = radius)
        val width = size.width * part()
        val rtl = layoutDirection == LayoutDirection.Rtl
        drawRoundRect(colors.primaryText, Offset(if (rtl) size.width - width else 0f, 0f), Size(width, size.height), radius)
        if (style == AppStyle.LANTERN) {
            val tip = Offset(if (rtl) size.width - width else width, size.height / 2)
            drawGlow(colors.primary, tip, 13.dp.toPx(), 0.6f)
            drawCircle(spot, 4.dp.toPx(), tip)
        }
    }
}
