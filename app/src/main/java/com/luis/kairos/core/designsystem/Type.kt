package com.luis.kairos.core.designsystem

import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text as MaterialText
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorProducer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.luis.kairos.R
import com.luis.kairos.core.data.AppStyle

// El chino no está en estas fuentes: Android usa la del sistema por su cuenta.
// Un archivo por peso: hay teléfonos que cambian una fuente variable por la del sistema.
private val Inter = FontFamily(
    Font(R.font.inter_light, FontWeight.Light),
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
    Font(R.font.inter_bold, FontWeight.Bold),
)

private val SpaceGrotesk = FontFamily(Font(R.font.space_grotesk_bold, FontWeight.Bold))

/** Sin ligaduras: en la hoja del reloj, cada letra va en su lugar. */
internal val JetBrainsMono = FontFamily(
    Font(R.font.jetbrains_mono_regular, FontWeight.Normal),
    Font(R.font.jetbrains_mono_medium, FontWeight.Medium),
    Font(R.font.jetbrains_mono_bold, FontWeight.Bold),
    Font(R.font.jetbrains_mono_extrabold, FontWeight.ExtraBold),
)

private const val TABULAR = "tnum"

/**
 * Escala de DESIGN.md y Figma. Las cifras que cambian son tabulares para que no brinquen.
 * Donde caben varias líneas, una palabra que no entra completa se parte con guion.
 */
class KairosType internal constructor(
    val clockKairos: TextStyle = TextStyle(
        fontFamily = Inter,
        fontWeight = FontWeight.Light,
        fontSize = 84.sp,
        lineHeight = 92.sp,
        letterSpacing = (-0.04).em,
        fontFeatureSettings = TABULAR,
    ),
    val clockCesium: TextStyle = TextStyle(
        fontFamily = SpaceGrotesk,
        fontWeight = FontWeight.Bold,
        fontSize = 132.sp,
        lineHeight = 132.sp,
        letterSpacing = (-0.06).em,
        fontFeatureSettings = TABULAR,
    ),
    val symbol: TextStyle = TextStyle(
        fontFamily = SpaceGrotesk,
        fontWeight = FontWeight.Bold,
        fontSize = 40.sp,
        lineHeight = 48.sp,
        letterSpacing = (-0.03).em,
    ),
    val onboardingNumber: TextStyle = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Light, fontSize = 176.sp, letterSpacing = (-0.06).em),
    val onboardingTitle: TextStyle = TextStyle(
        fontFamily = Inter,
        fontWeight = FontWeight.SemiBold,
        fontSize = 36.sp,
        lineHeight = 42.sp,
        letterSpacing = (-0.03).em,
        hyphens = Hyphens.Auto,
    ),
    val screenTitle: TextStyle = TextStyle(
        fontFamily = Inter,
        fontWeight = FontWeight.SemiBold,
        fontSize = 28.sp,
        letterSpacing = (-0.02).em,
    ),
    val subscreenTitle: TextStyle = TextStyle(
        fontFamily = Inter,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        letterSpacing = (-0.02).em,
        hyphens = Hyphens.Auto,
    ),
    val dialogTitle: TextStyle = TextStyle(
        fontFamily = Inter,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        hyphens = Hyphens.Auto,
    ),
    val clockStatus: TextStyle = TextStyle(fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 18.sp),
    val title: TextStyle = TextStyle(fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, hyphens = Hyphens.Auto),
    val body: TextStyle = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Normal, fontSize = 16.sp, hyphens = Hyphens.Auto),
    val support: TextStyle = TextStyle(
        fontFamily = Inter,
        fontWeight = FontWeight.Medium,
        fontSize = 15.sp,
        fontFeatureSettings = TABULAR,
        hyphens = Hyphens.Auto,
    ),
    val data: TextStyle = TextStyle(
        fontFamily = Inter,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        fontFeatureSettings = TABULAR,
        hyphens = Hyphens.Auto,
    ),
    val label: TextStyle = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Medium, fontSize = 13.sp, hyphens = Hyphens.Auto),
)

/** Kairos y Cesio. */
internal val InterType = KairosType()

private fun mono(size: TextUnit, weight: FontWeight, lineHeight: TextUnit = TextUnit.Unspecified) =
    TextStyle(fontFamily = JetBrainsMono, fontWeight = weight, fontSize = size, lineHeight = lineHeight, hyphens = Hyphens.Auto)

/** Un poco más chica que la de Inter: sus letras son más anchas y deben caber en los mismos lugares. */
internal val TerminalType = KairosType(
    symbol = mono(34.sp, FontWeight.ExtraBold, 48.sp),
    onboardingNumber = mono(150.sp, FontWeight.ExtraBold),
    onboardingTitle = mono(30.sp, FontWeight.Bold, 38.sp),
    screenTitle = mono(26.sp, FontWeight.Bold),
    subscreenTitle = mono(20.sp, FontWeight.Bold),
    dialogTitle = mono(17.sp, FontWeight.Bold, 24.sp),
    clockStatus = mono(16.sp, FontWeight.Bold),
    title = mono(15.sp, FontWeight.Bold),
    body = mono(13.5.sp, FontWeight.Normal),
    support = mono(13.sp, FontWeight.Medium),
    data = mono(12.5.sp, FontWeight.Medium),
    label = mono(12.sp, FontWeight.Medium),
)

/**
 * El texto de la app. En Terminal se ve en minúsculas, pero TalkBack lee el de siempre.
 * Con [asWritten] no cambia: es para los símbolos y para lo que el usuario escribió en un formulario.
 */
@Composable
fun Text(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    textAlign: TextAlign? = null,
    lineHeight: TextUnit = TextUnit.Unspecified,
    overflow: TextOverflow = TextOverflow.Clip,
    softWrap: Boolean = true,
    maxLines: Int = Int.MAX_VALUE,
    asWritten: Boolean = false,
    onTextLayout: ((TextLayoutResult) -> Unit)? = null,
    style: TextStyle = LocalTextStyle.current,
) = MaterialText(
    if (asWritten) text else shown(text),
    if (asWritten) modifier else modifier.spoken(text),
    color,
    textAlign = textAlign,
    lineHeight = lineHeight,
    overflow = overflow,
    softWrap = softWrap,
    maxLines = maxLines,
    onTextLayout = onTextLayout,
    style = style,
)

/** Como se ve [text] en este estilo. */
@Composable
@ReadOnlyComposable
internal fun shown(text: String): String = if (KairosTheme.style == AppStyle.TERMINAL) text.lowercase() else text

/** Lo que lee TalkBack, si no es lo que se ve. */
@Composable
@ReadOnlyComposable
internal fun Modifier.spoken(text: String): Modifier =
    if (KairosTheme.style == AppStyle.TERMINAL) semantics { this.text = AnnotatedString(text) } else this

/** Una sola línea que se encoge antes que cortarse, con letra grande o pantallas angostas. */
@Composable
internal fun FittedText(text: String, style: TextStyle, color: Color, modifier: Modifier = Modifier, asWritten: Boolean = false) =
    FittedText(text, style, { color }, modifier, asWritten)

/** Con el color leído al dibujar: puede cambiar en cada cuadro sin recomponer. */
@Composable
internal fun FittedText(text: String, style: TextStyle, color: ColorProducer, modifier: Modifier = Modifier, asWritten: Boolean = false) {
    BasicText(
        if (asWritten) text else shown(text),
        if (asWritten) modifier else modifier.spoken(text),
        style = LocalTextStyle.current.merge(style),
        maxLines = 1,
        color = color,
        // El mínimo va en dp: en sp también crecería con la letra y ya no alcanzaría a encogerse.
        autoSize = TextAutoSize.StepBased(minFontSize = with(LocalDensity.current) { 8.dp.toSp() }, maxFontSize = style.fontSize),
    )
}

/** Para los componentes de Material que ponen su propio estilo, como el calendario. */
internal fun KairosType.material(): Typography = Typography().run {
    val font = body.fontFamily
    copy(
        displayLarge = displayLarge.copy(fontFamily = font),
        displayMedium = displayMedium.copy(fontFamily = font),
        displaySmall = displaySmall.copy(fontFamily = font),
        headlineLarge = headlineLarge.copy(fontFamily = font),
        headlineMedium = headlineMedium.copy(fontFamily = font),
        headlineSmall = headlineSmall.copy(fontFamily = font),
        titleLarge = titleLarge.copy(fontFamily = font),
        titleMedium = titleMedium.copy(fontFamily = font),
        titleSmall = titleSmall.copy(fontFamily = font),
        bodyLarge = this@material.body,
        bodyMedium = bodyMedium.copy(fontFamily = font),
        bodySmall = bodySmall.copy(fontFamily = font),
        labelLarge = labelLarge.copy(fontFamily = font),
        labelMedium = labelMedium.copy(fontFamily = font),
        labelSmall = labelSmall.copy(fontFamily = font),
    )
}
