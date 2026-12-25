package com.luis.kairos.core.designsystem

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import com.luis.kairos.core.data.AppTheme
import com.luis.kairos.core.data.SubjectColor

// Único archivo de Kotlin con hex. Los roles de Kairos ocupan los de Material 3 (tabla en DESIGN.md).

private val White = Color(0xFFFFFFFF)
private val Black = Color(0xFF000000)
/** La sombra del modo claro. */
private val LightShade = Color(0xFF1C1C14)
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
    // En oscuro el acento vivo ya se lee como texto y ya sirve de bloque.
    focusText: Color = focus,
    restText: Color = rest,
    examText: Color = exam,
    focusBlock: Color = focus,
    restBlock: Color = rest,
    examBlock: Color = exam,
    onText: Color = onAccent,
    border: Color = textSecondary,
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
    inverseOnSurface = onText,
    outline = border,
    outlineVariant = elevated,
    error = Danger,
    onError = White,
    errorContainer = Danger,
    onErrorContainer = White,
    scrim = Black,
    // Ningún componente de Material usa los «fixed»: guardan lo que Kairos necesita y Material no tiene.
    primaryFixed = focusBlock,
    onPrimaryFixed = onAccent,
    onPrimaryFixedVariant = focusText,
    secondaryFixed = restBlock,
    onSecondaryFixed = onAccent,
    onSecondaryFixedVariant = restText,
    tertiaryFixed = examBlock,
    onTertiaryFixed = onAccent,
    onTertiaryFixedVariant = examText,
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

private val EmberLight = scheme(
    background = Color(0xFFEAEAE0),
    surface = Color(0xFFF6F6EF),
    elevated = Color(0xFFDDDDD0),
    text = Color(0xFF1B1B14),
    textSecondary = Color(0xFF606055),
    focus = Color(0xFFDE5D04),
    rest = Color(0xFF748B6E),
    exam = Color(0xFFD35E79),
    onAccent = Color(0xFF14100C),
    focusText = Color(0xFFA14302),
    restText = Color(0xFF51654C),
    examText = Color(0xFFA33B5A),
    focusBlock = Color(0xFFDE5D04),
    restBlock = Color(0xFF748B6E),
    onText = Color(0xFFF6F6EF),
)

private val SteelLight = scheme(
    background = Color(0xFFE3EBF1),
    surface = Color(0xFFF1F6FB),
    elevated = Color(0xFFD4DEE6),
    text = Color(0xFF161B20),
    textSecondary = Color(0xFF586068),
    focus = Color(0xFF3A89CE),
    rest = Color(0xFFAC7D1C),
    exam = Color(0xFFDB5D54),
    onAccent = Color(0xFF0A1018),
    focusText = Color(0xFF1D62A0),
    restText = Color(0xFF7E5900),
    examText = Color(0xFFAA3930),
    focusBlock = Color(0xFF3A89CE),
    restBlock = Color(0xFFAC7D1C),
    onText = Color(0xFFF1F6FB),
)

private val BoneLight = scheme(
    background = Color(0xFFEDE9E1),
    surface = Color(0xFFF8F5F0),
    elevated = Color(0xFFE1DCD1),
    text = Color(0xFF1D1A14),
    textSecondary = Color(0xFF635F55),
    focus = Color(0xFF4B4130),
    rest = Color(0xFF3E6474),
    exam = Color(0xFFA43F23),
    onAccent = Color(0xFFFCFAF6),
    focusText = Color(0xFF4B4130),
    restText = Color(0xFF3E6474),
    examText = Color(0xFFA43F23),
    focusBlock = Color(0xFF4B4130),
    restBlock = Color(0xFF3E6474),
    onText = Color(0xFFF8F5F0),
)

private val GroupsLight = scheme(
    background = Color(0xFFE7EBE7),
    surface = Color(0xFFF4F6F4),
    elevated = Color(0xFFD9DED9),
    text = Color(0xFF191B19),
    textSecondary = Color(0xFF5D605D),
    focus = Color(0xFF1F9939),
    rest = Color(0xFFC47000),
    exam = Color(0xFFA86BD2),
    onAccent = Color(0xFF0A0A0A),
    focusText = Color(0xFF006E25),
    restText = Color(0xFF8E5000),
    examText = Color(0xFF7F47A4),
    focusBlock = Color(0xFF92EA98),
    restBlock = Color(0xFFFEBB71),
    onText = Color(0xFFF4F6F4),
)

private val BlueLineLight = scheme(
    background = Color(0xFFE5EAF3),
    surface = Color(0xFFF2F6FD),
    elevated = Color(0xFFD6DCE9),
    text = Color(0xFF171B21),
    textSecondary = Color(0xFF5A5F6A),
    focus = Color(0xFF3D84EA),
    rest = Color(0xFF9F8216),
    exam = Color(0xFFDF5A4B),
    onAccent = Color(0xFF060911),
    focusText = Color(0xFF1D5BC0),
    restText = Color(0xFF755C04),
    examText = Color(0xFFAE3426),
    focusBlock = Color(0xFF95C0FF),
    restBlock = Color(0xFFF1D680),
    onText = Color(0xFFF2F6FD),
)

private val PaleGoldLight = scheme(
    background = Color(0xFFEFE9DB),
    surface = Color(0xFFF9F6EB),
    elevated = Color(0xFFE3DCC9),
    text = Color(0xFF1E1A10),
    textSecondary = Color(0xFF655F4F),
    focus = Color(0xFFA47F21),
    rest = Color(0xFF4E9085),
    exam = Color(0xFFCF654D),
    onAccent = Color(0xFF14120C),
    focusText = Color(0xFF795B04),
    restText = Color(0xFF266A60),
    examText = Color(0xFFA0422D),
    focusBlock = Color(0xFFE6C77C),
    restBlock = Color(0xFF93CBC0),
    onText = Color(0xFFF9F6EB),
)

// En Terminal claro, los bloques conservan los acentos del oscuro: los separa del fondo su borde.
private val Amber = scheme(
    background = Color(0xFF0F0C07),
    surface = Color(0xFF1C170D),
    elevated = Color(0xFF2A2314),
    text = Color(0xFFFFF6E0),
    textSecondary = Color(0xFFB5A583),
    focus = Color(0xFFFFB52E),
    rest = Color(0xFF7FD4C1),
    exam = Color(0xFFFF8370),
    onAccent = Color(0xFF191204),
)

private val AmberLight = scheme(
    background = Color(0xFFEFE9DB),
    surface = Color(0xFFF9F5ED),
    elevated = Color(0xFFE3DBC8),
    text = Color(0xFF1C1912),
    textSecondary = Color(0xFF615C50),
    focus = Color(0xFFB17A05),
    rest = Color(0xFF269380),
    exam = Color(0xFFD75F4E),
    onAccent = Color(0xFF191204),
    focusText = Color(0xFF7E5602),
    restText = Color(0xFF036B5B),
    examText = Color(0xFFA93527),
    focusBlock = Color(0xFFFFB52E),
    restBlock = Color(0xFF7FD4C1),
    examBlock = Color(0xFFFF8370),
    onText = Color(0xFFF9F5ED),
    border = Color(0xFF1C1912),
)

private val Magenta = scheme(
    background = Color(0xFF140A10),
    surface = Color(0xFF21121B),
    elevated = Color(0xFF321C29),
    text = Color(0xFFFFF0F7),
    textSecondary = Color(0xFFBC9FAF),
    focus = Color(0xFFFF7DB8),
    rest = Color(0xFF8FD8E8),
    exam = Color(0xFFFF9A6B),
    onAccent = Color(0xFF1C0812),
)

private val MagentaLight = scheme(
    background = Color(0xFFF5E4EA),
    surface = Color(0xFFFDF3F6),
    elevated = Color(0xFFEBD5DD),
    text = Color(0xFF1F171A),
    textSecondary = Color(0xFF66585D),
    focus = Color(0xFFD55793),
    rest = Color(0xFF198FA4),
    exam = Color(0xFFC9693A),
    onAccent = Color(0xFF1C0812),
    focusText = Color(0xFFA82C6C),
    restText = Color(0xFF026777),
    examText = Color(0xFF9E420A),
    focusBlock = Color(0xFFFF7DB8),
    restBlock = Color(0xFF8FD8E8),
    examBlock = Color(0xFFFF9A6B),
    onText = Color(0xFFFDF3F6),
    border = Color(0xFF1F171A),
)

private val Mint = scheme(
    background = Color(0xFF07110F),
    surface = Color(0xFF0F1F1C),
    elevated = Color(0xFF193029),
    text = Color(0xFFE9FAF5),
    textSecondary = Color(0xFF8FB0A6),
    focus = Color(0xFF7FD4C1),
    rest = Color(0xFFFFC46B),
    exam = Color(0xFFFF8F80),
    onAccent = Color(0xFF04140F),
)

private val MintLight = scheme(
    background = Color(0xFFDCEEE9),
    surface = Color(0xFFEEF9F6),
    elevated = Color(0xFFCAE2DC),
    text = Color(0xFF121C19),
    textSecondary = Color(0xFF51605C),
    focus = Color(0xFF079681),
    rest = Color(0xFFB17A11),
    exam = Color(0xFFD06558),
    onAccent = Color(0xFF04140F),
    focusText = Color(0xFF006C5C),
    restText = Color(0xFF825700),
    examText = Color(0xFFA33D32),
    focusBlock = Color(0xFF7FD4C1),
    restBlock = Color(0xFFFFC46B),
    examBlock = Color(0xFFFF8F80),
    onText = Color(0xFFEEF9F6),
    border = Color(0xFF121C19),
)

private val Will = scheme(
    background = Color(0xFF08120F),
    surface = Color(0xFF10201B),
    elevated = Color(0xFF1B312A),
    text = Color(0xFFF0F7F2),
    textSecondary = Color(0xFF9CB3A9),
    focus = Color(0xFF5FE0B0),
    rest = Color(0xFFE6C079),
    exam = Color(0xFFFF8A66),
    onAccent = Color(0xFF06120D),
)

private val WillLight = scheme(
    background = Color(0xFFE1EDE7),
    surface = Color(0xFFF1F8F4),
    elevated = Color(0xFFD1E0D9),
    text = Color(0xFF131C18),
    textSecondary = Color(0xFF526059),
    focus = Color(0xFF04976E),
    rest = Color(0xFFA48038),
    exam = Color(0xFFD46340),
    onAccent = Color(0xFF06120D),
    focusText = Color(0xFF036D4F),
    restText = Color(0xFF7C5901),
    examText = Color(0xFFA73A14),
    onText = Color(0xFFF1F8F4),
)

private val Fear = scheme(
    background = Color(0xFF0E1013),
    surface = Color(0xFF191C20),
    elevated = Color(0xFF272C32),
    text = Color(0xFFF5F6F7),
    textSecondary = Color(0xFFA6ACB3),
    focus = Color(0xFFEBDC55),
    rest = Color(0xFF8FB3C9),
    exam = Color(0xFFF58A7A),
    onAccent = Color(0xFF13120A),
)

private val FearLight = scheme(
    background = Color(0xFFEBEAE0),
    surface = Color(0xFFF7F6F0),
    elevated = Color(0xFFDEDCCE),
    text = Color(0xFF1B1A12),
    textSecondary = Color(0xFF5E5D50),
    focus = Color(0xFFA67E04),
    rest = Color(0xFF3D8CB6),
    exam = Color(0xFFCC6657),
    onAccent = Color(0xFF13120A),
    focusText = Color(0xFF785A00),
    restText = Color(0xFF06658E),
    examText = Color(0xFFA13F33),
    onText = Color(0xFFF7F6F0),
)

private val Hope = scheme(
    background = Color(0xFF081019),
    surface = Color(0xFF101C29),
    elevated = Color(0xFF1B2B3C),
    text = Color(0xFFEFF6FC),
    textSecondary = Color(0xFF9AAEC0),
    focus = Color(0xFF5CBDFF),
    rest = Color(0xFFF0C489),
    exam = Color(0xFFFF8F86),
    onAccent = Color(0xFF04101B),
)

private val HopeLight = scheme(
    background = Color(0xFFE2EBF2),
    surface = Color(0xFFF1F7FB),
    elevated = Color(0xFFD1DEE7),
    text = Color(0xFF131A20),
    textSecondary = Color(0xFF535E67),
    focus = Color(0xFF228CCB),
    rest = Color(0xFFA97B39),
    exam = Color(0xFFCE635C),
    onAccent = Color(0xFF04101B),
    focusText = Color(0xFF026496),
    restText = Color(0xFF815609),
    examText = Color(0xFFA33C38),
    onText = Color(0xFFF1F7FB),
)

fun AppTheme.colorScheme(light: Boolean): ColorScheme = when (this) {
    AppTheme.EMBER -> if (light) EmberLight else Ember
    AppTheme.STEEL -> if (light) SteelLight else Steel
    AppTheme.BONE -> if (light) BoneLight else Bone
    AppTheme.GROUPS -> if (light) GroupsLight else Groups
    AppTheme.BLUE_LINE -> if (light) BlueLineLight else BlueLine
    AppTheme.PALE_GOLD -> if (light) PaleGoldLight else PaleGold
    AppTheme.AMBER -> if (light) AmberLight else Amber
    AppTheme.MAGENTA -> if (light) MagentaLight else Magenta
    AppTheme.MINT -> if (light) MintLight else Mint
    AppTheme.WILL -> if (light) WillLight else Will
    AppTheme.FEAR -> if (light) FearLight else Fear
    AppTheme.HOPE -> if (light) HopeLight else Hope
}

val ColorScheme.isLight: Boolean get() = background.luminance() > 0.5f

/** El acento cuando es letra y, sobre `elevada`, también cuando es ícono, punto o marca. En lo demás va el vivo. */
val ColorScheme.primaryText: Color get() = onPrimaryFixedVariant
val ColorScheme.secondaryText: Color get() = onSecondaryFixedVariant
val ColorScheme.tertiaryText: Color get() = onTertiaryFixedVariant

/** Los bloques rellenos: el reloj de Cesio y lo elegido en Terminal. Llevan `onPrimary` encima. */
val ColorScheme.primaryBlock: Color get() = primaryFixed
val ColorScheme.secondaryBlock: Color get() = secondaryFixed
val ColorScheme.tertiaryBlock: Color get() = tertiaryFixed

/** El bloque de Cesio en pausa: el color de su fase, suavizado. Con más, el texto no llega a 4.5 a 1. */
internal fun ColorScheme.paused(block: Color): Color =
    block.copy(alpha = if (isLight) 0.45f else 0.30f).compositeOver(surfaceContainerHigh)

/** El centro del reloj de Linterna, alumbrado con el color de su fase. */
internal fun ColorScheme.lit(accent: Color): Color = accent.copy(alpha = 0.18f).compositeOver(surface)

/** Fondo de archivar; eliminar usa `error`. Ambos llevan `onError` encima. */
@Suppress("UnusedReceiverParameter")
val ColorScheme.archive: Color get() = Color(0xFF5C5F66)

/** Las cuatro capas de lo elevado: sombra abajo a la derecha, luz arriba a la izquierda y las dos por dentro. */
internal class Relief(val shade: Color, val light: Color, val innerShade: Color, val innerLight: Color)

/** «Vivo» es un relleno de acento, de examen o del color del texto. */
internal fun ColorScheme.relief(fill: Color): Relief {
    val vivid = fill == primary || fill == secondary || fill == tertiary || fill == onSurface
    return if (isLight) {
        Relief(
            shade = LightShade.copy(alpha = 0.15f),
            light = White.copy(alpha = 0.85f),
            innerShade = LightShade.copy(alpha = if (vivid) 0.14f else 0.07f),
            innerLight = White.copy(alpha = if (vivid) 0.30f else 0.90f),
        )
    } else {
        Relief(
            shade = Black.copy(alpha = 0.55f),
            light = White.copy(alpha = 0.06f),
            innerShade = Black.copy(alpha = if (vivid) 0.12f else 0.26f),
            innerLight = White.copy(alpha = if (vivid) 0.35f else 0.13f),
        )
    }
}

/** Nombre de la materia sobre su color. */
val ColorScheme.onSubject: Color get() = if (isLight) Color(0xFF1B1B18) else White

val SubjectColor.container: Color @Composable @ReadOnlyComposable get() = container(KairosTheme.colors.isLight)

val SubjectColor.ink: Color @Composable @ReadOnlyComposable get() = ink(KairosTheme.colors.isLight)

internal fun SubjectColor.container(light: Boolean): Color = when (this) {
    SubjectColor.GREEN -> if (light) Color(0xFFBDE4CA) else Color(0xFF12291D)
    SubjectColor.TURQUOISE -> if (light) Color(0xFFAFE5E4) else Color(0xFF0E2C2E)
    SubjectColor.BLUE -> if (light) Color(0xFFC3DBFE) else Color(0xFF132540)
    SubjectColor.VIOLET -> if (light) Color(0xFFE0D1F8) else Color(0xFF271B3D)
    SubjectColor.PINK -> if (light) Color(0xFFF8CBDB) else Color(0xFF3A1828)
    SubjectColor.CORAL -> if (light) Color(0xFFFBCDC2) else Color(0xFF3A1B15)
    SubjectColor.AMBER -> if (light) Color(0xFFEFD5B1) else Color(0xFF33260D)
    SubjectColor.OLIVE -> if (light) Color(0xFFD5DFB6) else Color(0xFF262B10)
}

internal fun SubjectColor.ink(light: Boolean): Color = when (this) {
    SubjectColor.GREEN -> if (light) Color(0xFF036639) else Color(0xFF7FE0A3)
    SubjectColor.TURQUOISE -> if (light) Color(0xFF056363) else Color(0xFF6FD6D0)
    SubjectColor.BLUE -> if (light) Color(0xFF1956AB) else Color(0xFF8FBCFF)
    SubjectColor.VIOLET -> if (light) Color(0xFF6F3EA4) else Color(0xFFC9A6F5)
    SubjectColor.PINK -> if (light) Color(0xFF9B2760) else Color(0xFFF5A0C0)
    SubjectColor.CORAL -> if (light) Color(0xFF9F301B) else Color(0xFFFF9C85)
    SubjectColor.AMBER -> if (light) Color(0xFF795001) else Color(0xFFF2C265)
    SubjectColor.OLIVE -> if (light) Color(0xFF535F01) else Color(0xFFC5D36B)
}
