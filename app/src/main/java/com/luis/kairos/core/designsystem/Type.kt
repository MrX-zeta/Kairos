package com.luis.kairos.core.designsystem

import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorProducer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.luis.kairos.R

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
object KairosType {
    val clockKairos = TextStyle(
        fontFamily = Inter,
        fontWeight = FontWeight.Light,
        fontSize = 84.sp,
        lineHeight = 92.sp,
        letterSpacing = (-0.04).em,
        fontFeatureSettings = TABULAR,
    )
    val clockCesium = TextStyle(
        fontFamily = SpaceGrotesk,
        fontWeight = FontWeight.Bold,
        fontSize = 132.sp,
        lineHeight = 132.sp,
        letterSpacing = (-0.06).em,
        fontFeatureSettings = TABULAR,
    )
    val symbol = TextStyle(
        fontFamily = SpaceGrotesk,
        fontWeight = FontWeight.Bold,
        fontSize = 40.sp,
        lineHeight = 48.sp,
        letterSpacing = (-0.03).em,
    )
    val onboardingNumber = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Light, fontSize = 176.sp, letterSpacing = (-0.06).em)
    val onboardingTitle = TextStyle(
        fontFamily = Inter,
        fontWeight = FontWeight.SemiBold,
        fontSize = 36.sp,
        lineHeight = 42.sp,
        letterSpacing = (-0.03).em,
        hyphens = Hyphens.Auto,
    )
    val screenTitle = TextStyle(
        fontFamily = Inter,
        fontWeight = FontWeight.SemiBold,
        fontSize = 28.sp,
        letterSpacing = (-0.02).em,
    )
    val subscreenTitle = TextStyle(
        fontFamily = Inter,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        letterSpacing = (-0.02).em,
        hyphens = Hyphens.Auto,
    )
    val dialogTitle = TextStyle(
        fontFamily = Inter,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        hyphens = Hyphens.Auto,
    )
    val clockStatus = TextStyle(fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
    val title = TextStyle(fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, hyphens = Hyphens.Auto)
    val body = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Normal, fontSize = 16.sp, hyphens = Hyphens.Auto)
    val support = TextStyle(
        fontFamily = Inter,
        fontWeight = FontWeight.Medium,
        fontSize = 15.sp,
        fontFeatureSettings = TABULAR,
        hyphens = Hyphens.Auto,
    )
    val data = TextStyle(
        fontFamily = Inter,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        fontFeatureSettings = TABULAR,
        hyphens = Hyphens.Auto,
    )
    val label = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Medium, fontSize = 13.sp, hyphens = Hyphens.Auto)
}

/** Una sola línea que se encoge antes que cortarse, con letra grande o pantallas angostas. */
@Composable
internal fun FittedText(text: String, style: TextStyle, color: Color, modifier: Modifier = Modifier) =
    FittedText(text, style, { color }, modifier)

/** Con el color leído al dibujar: puede cambiar en cada cuadro sin recomponer. */
@Composable
internal fun FittedText(text: String, style: TextStyle, color: ColorProducer, modifier: Modifier = Modifier) {
    BasicText(
        text,
        modifier,
        style = LocalTextStyle.current.merge(style),
        maxLines = 1,
        color = color,
        // El mínimo va en dp: en sp también crecería con la letra y ya no alcanzaría a encogerse.
        autoSize = TextAutoSize.StepBased(minFontSize = with(LocalDensity.current) { 8.dp.toSp() }, maxFontSize = style.fontSize),
    )
}

/** Para los componentes de Material que ponen su propio estilo, como el calendario. */
internal val MaterialTypography = Typography().run {
    copy(
        displayLarge = displayLarge.copy(fontFamily = Inter),
        displayMedium = displayMedium.copy(fontFamily = Inter),
        displaySmall = displaySmall.copy(fontFamily = Inter),
        headlineLarge = headlineLarge.copy(fontFamily = Inter),
        headlineMedium = headlineMedium.copy(fontFamily = Inter),
        headlineSmall = headlineSmall.copy(fontFamily = Inter),
        titleLarge = titleLarge.copy(fontFamily = Inter),
        titleMedium = titleMedium.copy(fontFamily = Inter),
        titleSmall = titleSmall.copy(fontFamily = Inter),
        bodyLarge = KairosType.body,
        bodyMedium = bodyMedium.copy(fontFamily = Inter),
        bodySmall = bodySmall.copy(fontFamily = Inter),
        labelLarge = labelLarge.copy(fontFamily = Inter),
        labelMedium = labelMedium.copy(fontFamily = Inter),
        labelSmall = labelSmall.copy(fontFamily = Inter),
    )
}
