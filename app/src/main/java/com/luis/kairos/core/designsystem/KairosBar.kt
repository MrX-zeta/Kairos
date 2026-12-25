package com.luis.kairos.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.luis.kairos.core.data.AppStyle

/** Una barra llena hasta [part], de 0 a 1. En Terminal, `[####··]`. */
@Composable
fun KairosBar(part: Float, color: Color, modifier: Modifier = Modifier) {
    if (KairosTheme.style == AppStyle.TERMINAL) {
        BoxWithConstraints(modifier) { TerminalBar({ part }, (maxWidth / BarCell).toInt() - 2, { color }) }
        return
    }
    Box(
        modifier
            .height(10.dp)
            .clip(CircleShape)
            .background(KairosTheme.colors.surfaceContainerHigh),
    ) {
        Box(
            Modifier
                .fillMaxWidth(part)
                .fillMaxHeight()
                .background(color, CircleShape),
        )
    }
}
