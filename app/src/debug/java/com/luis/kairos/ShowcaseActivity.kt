package com.luis.kairos

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.luis.kairos.core.data.AppTheme
import com.luis.kairos.core.data.SubjectColor
import com.luis.kairos.core.designsystem.KairosDialog
import com.luis.kairos.core.designsystem.KairosFab
import com.luis.kairos.core.designsystem.KairosSegmented
import com.luis.kairos.core.designsystem.KairosSnackbar
import com.luis.kairos.core.designsystem.KairosTheme
import com.luis.kairos.core.designsystem.Text
import com.luis.kairos.core.designsystem.archive
import com.luis.kairos.core.designsystem.container
import com.luis.kairos.core.designsystem.elevated
import com.luis.kairos.core.designsystem.ink
import com.luis.kairos.core.designsystem.primaryText

/** Tokens y componentes a la vista. Tocar un tema lo aplica. */
class ShowcaseActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))
        setContent { Showcase() }
    }
}

@Preview(heightDp = 1800)
@Composable
private fun Showcase() {
    var theme by remember { mutableStateOf(AppTheme.EMBER) }
    var section by remember { mutableIntStateOf(0) }
    var dialog by remember { mutableStateOf(false) }
    // Cada aviso lleva su número: dos seguidos con el mismo texto duran completos.
    var notice by remember { mutableStateOf<Int?>(null) }
    val notify = { notice = (notice ?: 0) + 1 }
    KairosTheme(theme) {
        val colors = KairosTheme.colors
        Column(
            Modifier
                .fillMaxSize()
                .background(colors.background)
                .verticalScroll(rememberScrollState())
                .safeDrawingPadding()
                .padding(KairosTheme.spacing.screenMargin),
            verticalArrangement = Arrangement.spacedBy(KairosTheme.spacing.betweenSections),
        ) {
            Swatches {
                AppTheme.entries.forEach {
                    Swatch(it.name, colors.surfaceContainerHigh, if (it == theme) colors.primaryText else colors.onSurface) {
                        theme = it
                    }
                }
            }
            KairosSegmented(listOf("Tokens", "Reloj", "Materias", "Controles"), section, { section = it })
            when (section) {
                0 -> TokenShowcase()
                1 -> ClockShowcase()
                2 -> CardShowcase()
                else -> ControlShowcase(onDialog = { dialog = true }, onSnackbar = notify)
            }
        }
        if (section == 3) {
            val bars = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            KairosFab(notify, notify, notify, bottomPadding = bars)
        }
        Box(
            Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(KairosTheme.spacing.screenMargin)
                .padding(bottom = 72.dp),
            contentAlignment = Alignment.BottomCenter,
        ) {
            KairosSnackbar(
                notice?.let { "Examen de Redes eliminado" },
                onDismiss = { notice = null },
                action = "Deshacer",
                onAction = { notice = null },
                key = notice,
                name = "Redes",
            )
        }
        if (dialog) {
            KairosDialog(
                "¿Eliminar el examen de Redes?",
                "También se borran sus dos avisos.",
                confirm = "Eliminar",
                onConfirm = { dialog = false; notify() },
                onDismiss = { dialog = false },
                names = listOf("Redes"),
            )
        }
    }
}

@Composable
private fun TokenShowcase() {
    val colors = KairosTheme.colors
    val type = KairosTheme.type
    Column(verticalArrangement = Arrangement.spacedBy(KairosTheme.spacing.betweenSections)) {
        Text("18:24", style = type.clockKairos, color = colors.onSurface)
        Text("18:24", style = type.clockCesium, color = colors.onSurface)
        Text("symbol Da 67", style = type.symbol, color = colors.primaryText)
        Text("screenTitle", style = type.screenTitle, color = colors.onSurface)
        Text("subscreenTitle", style = type.subscreenTitle, color = colors.onSurface)
        Text("title", style = type.title, color = colors.onSurface)
        Text("body", style = type.body, color = colors.onSurface)
        Text("data 0123456789", style = type.data, color = colors.onSurfaceVariant)
        Text("label", style = type.label, color = colors.onSurfaceVariant)
        Swatches {
            Swatch("surface", colors.surface, colors.onSurface)
            Swatch("elevated", colors.surfaceContainerHigh, colors.onSurfaceVariant)
            Swatch("focus", colors.primary, colors.onPrimary)
            Swatch("rest", colors.secondary, colors.onSecondary)
            Swatch("exam", colors.tertiary, colors.onTertiary)
            Swatch("error", colors.error, colors.onError)
            Swatch("archive", colors.archive, colors.onError)
        }
        Swatches { SubjectColor.entries.forEach { Swatch(it.name, it.container, it.ink) } }
        Swatches {
            Swatch("clock", colors.surface, colors.onSurface, KairosTheme.shapes.clock)
            Swatch("card", colors.surface, colors.onSurface, KairosTheme.shapes.card)
            Swatch("control", colors.surface, colors.onSurface, KairosTheme.shapes.control)
            Swatch("tab", colors.surface, colors.onSurface, KairosTheme.shapes.tab)
        }
    }
}

@Composable
private fun Swatches(content: @Composable () -> Unit) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(KairosTheme.spacing.betweenCards),
        verticalArrangement = Arrangement.spacedBy(KairosTheme.spacing.betweenCards),
    ) { content() }
}

@Composable
private fun Swatch(
    name: String,
    color: Color,
    ink: Color,
    shape: Shape = KairosTheme.shapes.card,
    onClick: () -> Unit = {},
) {
    Box(
        Modifier
            .size(width = 110.dp, height = 72.dp)
            .elevated(shape, color)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(name, style = KairosTheme.type.label, color = ink) }
}
