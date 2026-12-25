package com.luis.kairos.feature.onboarding

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import com.luis.kairos.R
import com.luis.kairos.core.data.Settings
import com.luis.kairos.core.data.Subject
import com.luis.kairos.core.data.SubjectColor
import com.luis.kairos.core.data.suggestSymbol
import com.luis.kairos.core.designsystem.FACE
import com.luis.kairos.core.designsystem.FocusBorder
import com.luis.kairos.core.designsystem.KairosMotion
import com.luis.kairos.core.designsystem.KairosTheme
import com.luis.kairos.core.designsystem.MARKS
import com.luis.kairos.core.designsystem.SubjectCell
import com.luis.kairos.core.designsystem.Text
import com.luis.kairos.core.designsystem.drawMarks
import com.luis.kairos.core.designsystem.drawRay
import com.luis.kairos.core.designsystem.tertiaryText
import java.time.LocalDate

// Cada ilustración recibe los milisegundos desde que empezó a entrar, y los lee solo al dibujar.

/** Lo que tarda Android en quitar el splash: antes, la primera entrada no se vería. */
private const val SPLASH_EXIT_MS = 300

private const val DIAL_MS = 700
private const val CELL_MS = KairosMotion.SCREEN_ENTER
private const val CALENDAR_MS = 250
private const val NOTICE_MS = 200
private const val EXAM_MS = 350

/** Cuándo se marca cada día, después de que apareció el calendario. */
private const val FIRST_NOTICE_AT = 300
private const val SECOND_NOTICE_AT = 450
private const val EXAM_AT = 700

/** Lo que dura la entrada de cada una. */
internal val EntranceMs = listOf(SPLASH_EXIT_MS + DIAL_MS, CELL_MS + KairosMotion.STAGGER * 11, EXAM_AT + EXAM_MS)

/** Pasa apenas de su tamaño y regresa. */
private val SubtleBounce = CubicBezierEasing(0.34f, 1.4f, 0.64f, 1f)

private fun progress(timeMs: Float, startMs: Int, durationMs: Int, easing: Easing = KairosMotion.easeOut) =
    easing.transform(((timeMs - startMs) / durationMs).coerceIn(0f, 1f))

/**
 * Mide [width] por [height], como en Figma, y se ajusta al lugar que haya sin cambiar de proporción.
 * Es solo un dibujo: su letra no sigue a la del teléfono y TalkBack lee el título.
 */
@Composable
private fun Stage(width: Float, height: Float, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) =
    BoxWithConstraints(
        modifier
            .fillMaxSize()
            .clearAndSetSemantics {},
    ) {
        val density = minOf(constraints.maxWidth / width, constraints.maxHeight / height)
        if (density > 0f) {
            CompositionLocalProvider(LocalDensity provides Density(density, fontScale = 1f)) { Box(Modifier.fillMaxSize(), content = content) }
        }
    }

/** Las marcas se encienden en orden mientras la manecilla gira a su lugar. */
@Composable
internal fun TimeIllustration(timeMs: () -> Float) = Stage(412f, 673f) {
    val colors = KairosTheme.colors
    Canvas(Modifier.fillMaxSize()) {
        // El centro va en la orilla: solo se ve la mitad izquierda, de la marca 50 a la 100.
        val center = Offset(size.width, 330.dp.toPx())
        val unit = 700.dp.toPx() / FACE
        val sweep = progress(timeMs(), SPLASH_EXIT_MS, DIAL_MS)
        val lit = sweep * (MARKS / 2 + 1)
        drawMarks(center, unit) { mark ->
            val order = if (mark == 0) MARKS / 2 else mark - MARKS / 2
            lerp(colors.surfaceContainerHigh, colors.primary, (lit - order).coerceIn(0f, 1f))
        }
        drawRay(center, unit, lerp(50f, 75f, sweep), 120f..166f, 5f, colors.onSurface)
    }
    Text(
        "${Settings().focusMinutes}",
        Modifier
            .align(Alignment.TopEnd)
            .offset(y = 222.dp)
            .width(206.dp),
        color = colors.onSurface,
        softWrap = false,
        style = KairosTheme.type.onboardingNumber,
    )
}

/** Los colores de cada celda, en el orden de `onboarding_sample_subjects`. */
private val CellColors = listOf(
    SubjectColor.VIOLET, SubjectColor.BLUE, SubjectColor.AMBER,
    SubjectColor.GREEN, SubjectColor.TURQUOISE, SubjectColor.PINK,
    SubjectColor.OLIVE, SubjectColor.CORAL, SubjectColor.VIOLET,
    SubjectColor.AMBER, SubjectColor.TURQUOISE, SubjectColor.GREEN,
)

/** Las celdas de Materias, al 80 %, entran en cascada. */
@Composable
internal fun SubjectsIllustration(timeMs: () -> Float) = Stage(412f / 0.8f, 546f / 0.8f, Modifier.statusBarsPadding()) {
    val subjects = stringArrayResource(R.array.onboarding_sample_subjects)
        .zip(CellColors) { name, color -> Subject(name = name, symbol = suggestSymbol(name), color = color) }
    Grid(subjects.chunked(3), gap = 10) { subject, row, column ->
        val index = row * 3 + column
        SubjectCell(
            subject,
            top = "",
            Modifier
                .size(width = 186.dp, height = 158.dp)
                .graphicsLayer {
                    val shown = progress(timeMs(), index * KairosMotion.STAGGER, CELL_MS)
                    // La última fila se va perdiendo hacia el texto.
                    alpha = if (row == 3) shown * 0.85f else shown
                    // 12 dp ya encogidos.
                    translationY = 15.dp.toPx() * (1 - shown)
                    // Sin capa aparte: esa capa recortaría la sombra.
                    compositingStrategy = CompositingStrategy.ModulateAlpha
                },
        )
    }
}

/** El calendario de Figma: el examen es el martes 29 de diciembre. */
private val CalendarStart = LocalDate.of(2026, 11, 23)
private val Exam = LocalDate.of(2026, 12, 29)

/** Aparece el calendario; luego se marcan los dos avisos y al final el examen. */
@Composable
internal fun ExamsIllustration(timeMs: () -> Float) = Stage(412f, 530f, Modifier.statusBarsPadding()) {
    val colors = KairosTheme.colors
    val days = List(6) { week -> List(5) { CalendarStart.plusDays(week * 7L + it) } }
    val number = KairosTheme.type.dialogTitle.copy(fontWeight = FontWeight.Medium)
    Grid(
        days,
        gap = 8,
        Modifier.graphicsLayer { alpha = progress(timeMs(), 0, CALENDAR_MS) },
    ) { day, week, _ ->
        Box {
            Day(day, colors.surface, colors.onSurfaceVariant, number, icon = null, Modifier.graphicsLayer { alpha = 0.35f + week * 0.1f })
            when (day) {
                Exam.minusWeeks(1), Exam.minusDays(1) -> Day(
                    day, colors.surfaceContainerHigh, colors.onSurface, number, R.drawable.ic_bell,
                    Modifier
                        .graphicsLayer {
                            alpha = progress(timeMs(), if (day == Exam.minusWeeks(1)) FIRST_NOTICE_AT else SECOND_NOTICE_AT, NOTICE_MS)
                        }
                        .border(FocusBorder, colors.tertiary, KairosTheme.shapes.group),
                    iconTint = colors.tertiaryText,
                )
                Exam -> Day(
                    day, colors.tertiary, colors.onTertiary, KairosTheme.type.symbol.copy(fontSize = 20.sp, lineHeight = 26.sp), R.drawable.ic_calendar,
                    Modifier.graphicsLayer {
                        alpha = progress(timeMs(), EXAM_AT, KairosMotion.PRESS)
                        val scale = lerp(0.8f, 1f, progress(timeMs(), EXAM_AT, EXAM_MS, SubtleBounce))
                        scaleX = scale
                        scaleY = scale
                    },
                    iconTint = colors.onTertiary,
                )
            }
        }
    }
}

@Composable
private fun Day(day: LocalDate, container: Color, ink: Color, style: TextStyle, icon: Int?, modifier: Modifier, iconTint: Color = ink) = Column(
    modifier
        .size(80.dp)
        .background(container, KairosTheme.shapes.group)
        .padding(12.dp),
    verticalArrangement = Arrangement.SpaceBetween,
) {
    Text("${day.dayOfMonth}", color = ink, style = style)
    if (icon != null) Icon(painterResource(icon), contentDescription = null, Modifier.size(20.dp), tint = iconTint)
}

/** Centrada y más ancha que la pantalla: las orillas se cortan a propósito. */
@Composable
private fun <T> BoxScope.Grid(rows: List<List<T>>, gap: Int, modifier: Modifier = Modifier, cell: @Composable (T, row: Int, column: Int) -> Unit) = Column(
    Modifier
        .align(Alignment.TopCenter)
        .wrapContentWidth(unbounded = true)
        .then(modifier),
    verticalArrangement = Arrangement.spacedBy(gap.dp),
) {
    rows.forEachIndexed { row, items ->
        Row(horizontalArrangement = Arrangement.spacedBy(gap.dp)) {
            items.forEachIndexed { column, item -> cell(item, row, column) }
        }
    }
}

@Preview(widthDp = 412, heightDp = 673)
@Composable
private fun TimePreview() = KairosTheme { TimeIllustration { EntranceMs[0].toFloat() } }

@Preview(widthDp = 412, heightDp = 590)
@Composable
private fun SubjectsPreview() = KairosTheme { SubjectsIllustration { EntranceMs[1].toFloat() } }

@Preview(widthDp = 412, heightDp = 570)
@Composable
private fun ExamsPreview() = KairosTheme { ExamsIllustration { EntranceMs[2].toFloat() } }
