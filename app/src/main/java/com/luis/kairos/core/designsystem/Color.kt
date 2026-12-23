package com.luis.kairos.core.designsystem

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.graphics.Color
import com.luis.kairos.core.data.AppTheme
import com.luis.kairos.core.data.SubjectColor

// Único archivo de Kotlin con hex. Los roles de Kairos ocupan los de Material 3 (tabla en DESIGN.md).

private val White = Color(0xFFFFFFFF)
private val Black = Color(0xFF000000)
private val Danger = Color(0xFFC93A3A)

private fun scheme(
    background: Color,
    surface: Color,
    elevated: Color,
    text: Color,
    textSecondary: Color,
    focus: Color,
    rest: Color,
    exam: Color,
    onAccent: Color,
) = darkColorScheme(
    background = background,
    onBackground = text,
    surface = surface,
    onSurface = text,
    onSurfaceVariant = textSecondary,
    surfaceVariant = elevated,
    surfaceDim = background,
    surfaceBright = elevated,
    surfaceContainerLowest = background,
    surfaceContainerLow = surface,
    surfaceContainer = surface,
    surfaceContainerHigh = elevated,
    surfaceContainerHighest = elevated,
    surfaceTint = surface,
    primary = focus,
    onPrimary = onAccent,
    primaryContainer = elevated,
    onPrimaryContainer = text,
    inversePrimary = focus,
    secondary = rest,
    onSecondary = onAccent,
    secondaryContainer = elevated,
    onSecondaryContainer = text,
    tertiary = exam,
    onTertiary = onAccent,
    tertiaryContainer = elevated,
    onTertiaryContainer = text,
    inverseSurface = text,
    inverseOnSurface = background,
    outline = textSecondary,
    outlineVariant = elevated,
    error = Danger,
    onError = White,
    errorContainer = Danger,
    onErrorContainer = White,
    scrim = Black,
)

private val Ember = scheme(
    background = Color(0xFF0E0F0B),
    surface = Color(0xFF191B15),
    elevated = Color(0xFF272A21),
    text = White,
    textSecondary = Color(0xFFA6AB9D),
    focus = Color(0xFFFE813C),
    rest = Color(0xFF8C9A87),
    exam = Color(0xFFD88087),
    onAccent = Color(0xFF14100C),
)

private val Steel = scheme(
    background = Color(0xFF0B0E12),
    surface = Color(0xFF151A21),
    elevated = Color(0xFF212933),
    text = Color(0xFFF2F6FA),
    textSecondary = Color(0xFF98A5B3),
    focus = Color(0xFF9CC4F2),
    rest = Color(0xFFE5C07B),
    exam = Color(0xFFF08A7C),
    onAccent = Color(0xFF0A1018),
)

private val Bone = scheme(
    background = Color(0xFF111111),
    surface = Color(0xFF1C1C1B),
    elevated = Color(0xFF2A2A28),
    text = Color(0xFFFAFAF7),
    textSecondary = Color(0xFFA5A49E),
    focus = Color(0xFFEFE7D6),
    rest = Color(0xFF8FA3AD),
    exam = Color(0xFFE8785A),
    onAccent = Color(0xFF15140F),
)

private val Groups = scheme(
    background = Black,
    surface = Color(0xFF161616),
    elevated = Color(0xFF262626),
    text = White,
    textSecondary = Color(0xFFA8A8A8),
    focus = Color(0xFFB8FEA9),
    rest = Color(0xFFFFB35F),
    exam = Color(0xFFAE7ED0),
    onAccent = Color(0xFF0A0A0A),
)

private val BlueLine = scheme(
    background = Color(0xFF060911),
    surface = Color(0xFF111726),
    elevated = Color(0xFF1D263B),
    text = Color(0xFFF3F6FF),
    textSecondary = Color(0xFF9AA6C2),
    focus = Color(0xFF7FB2FF),
    rest = Color(0xFFF5D67B),
    exam = Color(0xFFFF8F7D),
    onAccent = Color(0xFF060911),
)

private val PaleGold = scheme(
    background = Color(0xFF0F0E0B),
    surface = Color(0xFF1B1914),
    elevated = Color(0xFF2A271F),
    text = Color(0xFFFBF8F0),
    textSecondary = Color(0xFFADA796),
    focus = Color(0xFFE9D08F),
    rest = Color(0xFF86B3AB),
    exam = Color(0xFFE28672),
    onAccent = Color(0xFF14120C),
)

val AppTheme.colorScheme: ColorScheme
    get() = when (this) {
        AppTheme.EMBER -> Ember
        AppTheme.STEEL -> Steel
        AppTheme.BONE -> Bone
        AppTheme.GROUPS -> Groups
        AppTheme.BLUE_LINE -> BlueLine
        AppTheme.PALE_GOLD -> PaleGold
    }

/** Fondo de archivar; eliminar usa `error`. Ambos llevan `onError` encima. */
@Suppress("UnusedReceiverParameter")
val ColorScheme.archive: Color get() = Color(0xFF5C5F66)

/** Filo superior y sombra de lo elevado. */
@Suppress("UnusedReceiverParameter")
val ColorScheme.edge: Color get() = Color(0x14FFFFFF)

@Suppress("UnusedReceiverParameter")
val ColorScheme.shadow: Color get() = Color(0x59000000)

/** Nombre de la materia sobre su color. */
@Suppress("UnusedReceiverParameter")
val ColorScheme.onSubject: Color get() = White

val SubjectColor.container: Color
    get() = when (this) {
        SubjectColor.GREEN -> Color(0xFF12291D)
        SubjectColor.TURQUOISE -> Color(0xFF0E2C2E)
        SubjectColor.BLUE -> Color(0xFF132540)
        SubjectColor.VIOLET -> Color(0xFF271B3D)
        SubjectColor.PINK -> Color(0xFF3A1828)
        SubjectColor.CORAL -> Color(0xFF3A1B15)
        SubjectColor.AMBER -> Color(0xFF33260D)
        SubjectColor.OLIVE -> Color(0xFF262B10)
    }

val SubjectColor.ink: Color
    get() = when (this) {
        SubjectColor.GREEN -> Color(0xFF7FE0A3)
        SubjectColor.TURQUOISE -> Color(0xFF6FD6D0)
        SubjectColor.BLUE -> Color(0xFF8FBCFF)
        SubjectColor.VIOLET -> Color(0xFFC9A6F5)
        SubjectColor.PINK -> Color(0xFFF5A0C0)
        SubjectColor.CORAL -> Color(0xFFFF9C85)
        SubjectColor.AMBER -> Color(0xFFF2C265)
        SubjectColor.OLIVE -> Color(0xFFC5D36B)
    }
