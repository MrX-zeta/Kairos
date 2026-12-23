package com.luis.kairos.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.luis.kairos.AppContainer
import com.luis.kairos.R
import com.luis.kairos.core.data.DeviceClock
import com.luis.kairos.core.data.Settings
import com.luis.kairos.core.designsystem.FabClearance
import com.luis.kairos.core.designsystem.KairosFab
import com.luis.kairos.core.designsystem.KairosMotion
import com.luis.kairos.core.designsystem.KairosSnackbar
import com.luis.kairos.core.designsystem.KairosTheme
import com.luis.kairos.feature.home.HomeScreen
import com.luis.kairos.feature.home.HomeViewModel
import com.luis.kairos.feature.sessions.SessionsScreen
import com.luis.kairos.feature.sessions.SessionsViewModel
import com.luis.kairos.feature.sessions.SubjectFormScreen
import com.luis.kairos.feature.sessions.SubjectFormViewModel

private const val SETTINGS = "settings"
private const val SEARCH = "search"
private const val NEW_EXAM = "exams/new"
private const val NEW_SESSION = "planned-sessions/new"

/** El mismo formulario crea y edita: sin `id`, la materia es nueva. */
private const val SUBJECT_FORM = "subjects/form"
private const val SUBJECT_ID = "id"
private const val SUBJECT_FORM_ROUTE = "$SUBJECT_FORM?$SUBJECT_ID={$SUBJECT_ID}"

/** Las pantallas, la barra inferior y lo que va encima: el botón de agregar y los avisos. */
@Composable
fun KairosNavHost(
    container: AppContainer,
    settings: Settings,
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController(),
) {
    val entry by navController.currentBackStackEntryAsState()
    // En el primer cuadro todavía no hay destino: sin esto, la barra aparecería tarde.
    val route = entry?.destination?.route ?: TopDestination.HOME.route
    val top = TopDestination.entries.find { it.route == route }
    val enter = fadeIn(tween(KairosMotion.SCREEN_ENTER, easing = KairosMotion.easeOut))
    val exit = fadeOut(tween(KairosMotion.SCREEN_EXIT, easing = KairosMotion.easeOut))
    var notice by rememberSaveable { mutableStateOf<String?>(null) }
    var barHeight by remember { mutableIntStateOf(0) }
    val barDp = with(LocalDensity.current) { barHeight.toDp() }
    val addSubject = { navController.open(SUBJECT_FORM) }
    Box(modifier) {
        Scaffold(
            bottomBar = {
                AnimatedVisibility(top != null, enter = enter, exit = exit) {
                    KairosBottomBar(top, onSelect = { navController.openTop(it) }, Modifier.onSizeChanged { barHeight = it.height })
                }
            },
            contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
        ) { padding ->
            // Leídos dentro de cada destino: si cambian, el grafo no se vuelve a crear.
            val barPadding by rememberUpdatedState(padding)
            val currentSettings by rememberUpdatedState(settings)
            NavHost(
                navController,
                startDestination = TopDestination.HOME.route,
                enterTransition = { enter },
                exitTransition = { exit },
            ) {
                composable(TopDestination.HOME.route) {
                    HomeScreen(
                        viewModel {
                            HomeViewModel(
                                container.timer,
                                currentSettings,
                                container.settings.settings,
                                overviews = container.subjects.overviews(),
                            )
                        },
                        onSettings = { navController.open(SETTINGS) },
                        onAddSubject = addSubject,
                        Modifier.padding(barPadding),
                    )
                }
                composable(TopDestination.SESSIONS.route) {
                    SessionsScreen(
                        viewModel { SessionsViewModel(container.subjects.subjects, DeviceClock) },
                        onSearch = { navController.open(SEARCH) },
                        onAddSubject = addSubject,
                        onEditSubject = { navController.open("$SUBJECT_FORM?$SUBJECT_ID=$it") },
                        exams = { EmptyScreen(stringResource(R.string.sessions_exams)) },
                        Modifier.padding(barPadding),
                    )
                }
                composable(TopDestination.STATS.route) {
                    EmptyScreen(stringResource(R.string.nav_stats), Modifier.padding(barPadding))
                }
                composable(
                    SUBJECT_FORM_ROUTE,
                    listOf(navArgument(SUBJECT_ID) { type = NavType.LongType; defaultValue = 0L }),
                ) { entry ->
                    val id = entry.arguments?.getLong(SUBJECT_ID) ?: 0L
                    // Por su ruta y no por la de arriba: un segundo toque no cierra también la pantalla de atrás.
                    val close = { navController.popBackStack(SUBJECT_FORM_ROUTE, inclusive = true) }
                    SubjectFormScreen(
                        viewModel { SubjectFormViewModel(id, createSavedStateHandle(), container.subjects) },
                        onClose = { close() },
                        onDone = { message -> notice = message; close() },
                        Modifier.safeDrawingPadding(),
                    )
                }
                mapOf(
                    SETTINGS to R.string.home_settings,
                    SEARCH to R.string.search_hint,
                    NEW_EXAM to R.string.exam_new_title,
                    NEW_SESSION to R.string.session_new_title,
                ).forEach { (route, title) ->
                    composable(route) { EmptyScreen(stringResource(title), Modifier.safeDrawingPadding()) }
                }
            }
        }
        val sessions = top == TopDestination.SESSIONS
        AnimatedVisibility(sessions, enter = enter, exit = exit) {
            KairosFab(
                onAddSession = { navController.open(NEW_SESSION) },
                onAddExam = { navController.open(NEW_EXAM) },
                onAddSubject = addSubject,
                bottomPadding = barDp,
            )
        }
        KairosSnackbar(
            notice,
            onDismiss = { notice = null },
            Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                .padding(horizontal = KairosTheme.spacing.screenMargin)
                .padding(bottom = barDp + if (sessions) FabClearance else KairosTheme.spacing.screenMargin),
        )
    }
}

/** Dos toques seguidos no abren la pantalla dos veces. */
private fun NavHostController.open(route: String) = navigate(route) { launchSingleTop = true }

private fun NavHostController.openTop(destination: TopDestination) = navigate(destination.route) {
    popUpTo(graph.findStartDestination().id) { saveState = true }
    launchSingleTop = true
    restoreState = true
}

/** Marcador mientras cada pantalla se construye en su etapa. */
@Composable
private fun EmptyScreen(title: String, modifier: Modifier = Modifier) {
    Text(
        title,
        modifier
            .fillMaxSize()
            .padding(KairosTheme.spacing.screenMargin)
            .semantics { heading() },
        color = KairosTheme.colors.onSurface,
        style = KairosTheme.type.screenTitle,
    )
}
