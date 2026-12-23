package com.luis.kairos.feature.onboarding

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.core.content.ContextCompat
import com.luis.kairos.R
import com.luis.kairos.core.designsystem.KairosButton
import com.luis.kairos.core.designsystem.KairosMotion
import com.luis.kairos.core.designsystem.KairosTheme
import com.luis.kairos.core.designsystem.pressable
import kotlin.math.ceil
import kotlin.math.floor
import kotlinx.coroutines.launch

internal enum class OnboardingStep { PAGES, ASK_NOTICES, NO_NOTICES }

private val Titles = listOf(R.string.onboarding_time, R.string.onboarding_subjects, R.string.onboarding_exams)

/** La ilustración recorre esta parte menos que el texto. */
private const val PARALLAX = 0.2f

/** Se ve una sola vez. Al final pide el permiso de avisos si Android lo exige y todavía falta. */
@Composable
fun OnboardingScreen(onFinish: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var step by rememberSaveable { mutableStateOf(OnboardingStep.PAGES) }
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) onFinish() else step = OnboardingStep.NO_NOTICES
    }
    OnboardingScreen(
        step,
        onPagesDone = { if (context.canNotify()) onFinish() else step = OnboardingStep.ASK_NOTICES },
        onAllow = { if (Build.VERSION.SDK_INT >= 33) request.launch(Manifest.permission.POST_NOTIFICATIONS) },
        onDeny = { step = OnboardingStep.NO_NOTICES },
        onFinish = onFinish,
        modifier,
    )
}

/** Antes de Android 13 no hay permiso que pedir. */
private fun Context.canNotify() = Build.VERSION.SDK_INT < 33 ||
    ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

@Composable
internal fun OnboardingScreen(
    step: OnboardingStep,
    onPagesDone: () -> Unit,
    onAllow: () -> Unit,
    onDeny: () -> Unit,
    onFinish: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedContent(
        step,
        modifier
            .fillMaxSize()
            .background(KairosTheme.colors.background),
        transitionSpec = {
            fadeIn(tween(KairosMotion.SCREEN_ENTER, easing = KairosMotion.easeOut)) togetherWith
                fadeOut(tween(KairosMotion.SCREEN_EXIT, easing = KairosMotion.easeOut))
        },
    ) {
        when (it) {
            OnboardingStep.PAGES -> Pages(onPagesDone)
            OnboardingStep.ASK_NOTICES -> Notices(R.string.onboarding_notices, R.string.onboarding_notices_text) {
                Actions(stringResource(R.string.onboarding_notices_allow), onAllow, stringResource(R.string.onboarding_notices_deny), onDeny)
            }
            OnboardingStep.NO_NOTICES -> Notices(R.string.onboarding_no_notices, R.string.onboarding_no_notices_text) {
                Actions(stringResource(R.string.onboarding_start), onFinish)
            }
        }
    }
}

@Composable
private fun Pages(onDone: () -> Unit) {
    val pager = rememberPagerState { Titles.size }
    val scope = rememberCoroutineScope()
    val last = pager.targetPage == Titles.lastIndex
    // El último paso cuya ilustración ya entró: ninguna vuelve a entrar, ni al regresar ni al girar el teléfono.
    var entered by rememberSaveable { mutableIntStateOf(-1) }
    val times = remember { EntranceMs.mapIndexed { page, total -> Animatable(if (page <= entered) total.toFloat() else 0f) } }
    LaunchedEffect(pager) {
        // Empieza en cuanto se sabe a dónde va el dedo, sin esperar a que la página llegue.
        snapshotFlow { pager.targetPage }.collect { target ->
            while (entered < target) {
                val page = ++entered
                launch { times[page].animateTo(EntranceMs[page].toFloat(), tween(EntranceMs[page], easing = LinearEasing)) }
            }
        }
    }
    BackHandler(pager.targetPage > 0) { scope.launch { pager.animateScrollToPage(pager.targetPage - 1) } }
    Column(Modifier.fillMaxSize()) {
        HorizontalPager(pager, Modifier.weight(1f)) { page ->
            Column(Modifier.fillMaxSize()) {
                Box(
                    Modifier
                        .weight(1f)
                        .clipToBounds()
                        .graphicsLayer { translationX = pager.offsetFrom(page) * size.width * PARALLAX },
                ) {
                    val time = { times[page].value }
                    when (page) {
                        0 -> TimeIllustration(time)
                        1 -> SubjectsIllustration(time)
                        else -> ExamsIllustration(time)
                    }
                }
                // Con letra muy grande en una pantalla chica no cabría completo.
                Title(Titles[page], Modifier.verticalScroll(rememberScrollState()))
            }
        }
        Controls {
            Progress(pager)
            Actions(
                stringResource(if (last) R.string.onboarding_start else R.string.onboarding_next),
                onMain = { if (last) onDone() else scope.launch { pager.animateScrollToPage(pager.targetPage + 1) } },
                stringResource(R.string.onboarding_skip),
                onDone,
            )
        }
    }
}

/** Cuántas páginas se ha alejado: positivo hacia la izquierda. */
private fun PagerState.offsetFrom(page: Int) = currentPage - page + currentPageOffsetFraction

/** La explicación del permiso y lo que se pierde sin él. */
@Composable
private fun Notices(title: Int, text: Int, actions: @Composable ColumnScope.() -> Unit) {
    val colors = KairosTheme.colors
    Column(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState(), reverseScrolling = true)
                .safeDrawingPadding(),
            verticalArrangement = Arrangement.Bottom,
        ) {
            Icon(
                painterResource(R.drawable.ic_bell),
                contentDescription = null,
                Modifier
                    .padding(start = SideMargin, bottom = 20.dp)
                    .size(48.dp),
                tint = colors.primary,
            )
            Title(title)
            Text(
                stringResource(text),
                Modifier.padding(start = SideMargin, top = 12.dp, end = SideMargin),
                color = colors.onSurfaceVariant,
                style = KairosTheme.type.body.copy(lineHeight = 24.sp),
            )
        }
        Controls(actions)
    }
}

private val SideMargin = 24.dp

@Composable
private fun Title(text: Int, modifier: Modifier = Modifier) = Text(
    stringResource(text),
    modifier
        .fillMaxWidth()
        .padding(horizontal = SideMargin)
        .semantics { heading() },
    color = KairosTheme.colors.onSurface,
    style = KairosTheme.type.onboardingTitle,
)

/** Lo que se queda quieto debajo de las páginas. */
@Composable
private fun Controls(content: @Composable ColumnScope.() -> Unit) = Column(
    Modifier
        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
        .padding(start = SideMargin, top = 28.dp, end = SideMargin, bottom = 8.dp),
    verticalArrangement = Arrangement.spacedBy(28.dp),
    content = content,
)

@Composable
private fun Actions(main: String, onMain: () -> Unit, other: String? = null, onOther: () -> Unit = {}) {
    Row(horizontalArrangement = Arrangement.spacedBy(KairosTheme.spacing.betweenCards)) {
        if (other != null) {
            Box(
                Modifier
                    .widthIn(min = 120.dp)
                    .heightIn(min = 64.dp)
                    .pressable(KairosTheme.shapes.card, Color.Transparent, flat = true, onClick = onOther),
                contentAlignment = Alignment.Center,
            ) {
                Text(other, color = KairosTheme.colors.onSurfaceVariant, style = KairosTheme.type.title)
            }
        }
        KairosButton(main, onMain, Modifier.weight(1f))
    }
}

/** La píldora se estira hasta el paso nuevo y después suelta el anterior, al ritmo del dedo. */
@Composable
private fun Progress(pager: PagerState) {
    val pill = KairosTheme.colors.primary
    val dot = KairosTheme.colors.surfaceContainerHigh
    val spoken = stringResource(R.string.onboarding_step, pager.targetPage + 1, Titles.size)
    Canvas(
        Modifier
            .size(width = 64.dp, height = 8.dp)
            .semantics { contentDescription = spoken },
    ) {
        val unit = size.height
        fun bar(from: Float, to: Float, color: Color) =
            drawRoundRect(color, Offset(from * unit, 0f), Size((to - from) * unit, unit), CornerRadius(unit / 2))
        // La píldora mide 4 puntos, y cada paso avanza 2: un punto y su hueco.
        val position = pager.currentPage + pager.currentPageOffsetFraction
        val step = floor(position).coerceAtLeast(0f)
        val moved = position - step
        Titles.indices.forEach {
            if (it < ceil(position)) bar(it * 2f, it * 2f + 1, dot)
            if (it > step) bar(it * 2f + 3, it * 2f + 4, dot)
        }
        bar(
            from = 2 * (step + lerp(-1f, 1f, moved).coerceAtLeast(0f)),
            to = 2 * (step + (moved * 2).coerceAtMost(1f)) + 4,
            pill,
        )
    }
}

@Preview(widthDp = 412, heightDp = 917)
@Composable
private fun OnboardingPreview() = OnboardingPreview(OnboardingStep.PAGES)

@Preview(widthDp = 412, heightDp = 917)
@Composable
private fun OnboardingAskPreview() = OnboardingPreview(OnboardingStep.ASK_NOTICES)

@Preview(widthDp = 360, heightDp = 640, fontScale = 2f)
@Composable
private fun OnboardingNoNoticesPreview() = OnboardingPreview(OnboardingStep.NO_NOTICES)

@Composable
private fun OnboardingPreview(step: OnboardingStep) = KairosTheme { OnboardingScreen(step, {}, {}, {}, {}) }
