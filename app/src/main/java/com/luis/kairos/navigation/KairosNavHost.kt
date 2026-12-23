package com.luis.kairos.navigation

import android.content.Intent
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
import androidx.compose.runtime.LaunchedEffect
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavGraphBuilder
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
import com.luis.kairos.core.reminders.ACTION_EXAMS
import com.luis.kairos.feature.exams.ExamFormScreen
import com.luis.kairos.feature.exams.ExamFormViewModel
import com.luis.kairos.feature.exams.ExamsTab
import com.luis.kairos.feature.exams.ExamsViewModel
import com.luis.kairos.feature.home.HomeScreen
import com.luis.kairos.feature.home.HomeViewModel
import com.luis.kairos.feature.sessions.SessionsScreen
import com.luis.kairos.feature.sessions.SessionsTab
import com.luis.kairos.feature.sessions.SessionsViewModel
import com.luis.kairos.feature.sessions.SubjectFormScreen
import com.luis.kairos.feature.sessions.SubjectFormViewModel
import kotlinx.coroutines.flow.first

private const val SETTINGS = "settings"
private const val SEARCH = "search"
private const val NEW_SESSION = "planned-sessions/new"

/** El mismo formulario crea y edita: sin `id`, la materia o el examen es nuevo. */
private const val ID = "id"
private const val SUBJECT_FORM = "subjects/form"
private const val EXAM_FORM = "exams/form"
private const val WITH_ID = "?$ID={$ID}"

/** Las pantallas, la barra inferior y lo que va encima: el botón de agregar y los avisos. */
@Composable
fun KairosNavHost(
    container: AppContainer,
    settings: Settings,
    opened: Intent?,
    onOpened: () -> Unit,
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
    val addExam = { navController.open(EXAM_FORM) }
    var sessionsTab by rememberSaveable { mutableStateOf(SessionsTab.SCHEDULE) }
    val exams = viewModel { ExamsViewModel(container.exams) }
    val removed by exams.removed.collectAsStateWithLifecycle()
    val show = { message: String -> exams.forget(); notice = message }
    // La actividad es pública: otra app también puede mandar esto, y lo más que logra es abrir la pestaña.
    LaunchedEffect(opened) {
        if (opened?.action == ACTION_EXAMS) {
            sessionsTab = SessionsTab.EXAMS
            // Al abrir la app desde el aviso, el grafo todavía no existe.
            navController.currentBackStackEntryFlow.first()
            // Encima de lo que esté abierto: un formulario a medias sigue ahí al volver.
            navController.open(TopDestination.SESSIONS.route)
        }
        onOpened()
    }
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
                        sessionsTab,
                        onSelectTab = { sessionsTab = it },
                        onSearch = { navController.open(SEARCH) },
                        onAddSubject = addSubject,
                        onEditSubject = { navController.open("$SUBJECT_FORM?$ID=$it") },
                        exams = { ExamsTab(exams, addExam, onEdit = { navController.open("$EXAM_FORM?$ID=$it") }) },
                        Modifier.padding(barPadding),
                    )
                }
                composable(TopDestination.STATS.route) {
                    EmptyScreen(stringResource(R.string.nav_stats), Modifier.padding(barPadding))
                }
                form(SUBJECT_FORM, navController) { id, close ->
                    SubjectFormScreen(
                        viewModel { SubjectFormViewModel(id, createSavedStateHandle(), container.subjects) },
                        onClose = close,
                        onDone = { message -> show(message); close() },
                        Modifier.safeDrawingPadding(),
                    )
                }
                form(EXAM_FORM, navController) { id, close ->
                    ExamFormScreen(
                        viewModel {
                            ExamFormViewModel(id, createSavedStateHandle(), container.exams, container.subjects.subjects, DeviceClock)
                        },
                        addSubject,
                        onClose = close,
                        onDone = { message -> show(message); close() },
                        Modifier.safeDrawingPadding(),
                    )
                }
                mapOf(
                    SETTINGS to R.string.home_settings,
                    SEARCH to R.string.search_hint,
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
                onAddExam = addExam,
                onAddSubject = addSubject,
                bottomPadding = barDp,
            )
        }
        KairosSnackbar(
            removed?.let { stringResource(if (it.archived) R.string.exam_archived else R.string.exam_deleted, it.exam.subject.name) }
                ?: notice,
            onDismiss = { notice = null; exams.forget() },
            Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                .padding(horizontal = KairosTheme.spacing.screenMargin)
                .padding(bottom = barDp + if (sessions) FabClearance else KairosTheme.spacing.screenMargin),
            action = removed?.let { stringResource(R.string.snackbar_undo) },
            onAction = { notice = null; exams.undo() },
            key = removed ?: notice,
        )
    }
}

/** Un formulario con `id` opcional. */
private fun NavGraphBuilder.form(
    route: String,
    navController: NavHostController,
    content: @Composable (id: Long, close: () -> Unit) -> Unit,
) = composable(route + WITH_ID, listOf(navArgument(ID) { type = NavType.LongType; defaultValue = 0L })) { entry ->
    // Por su ruta y no por la de arriba: un segundo toque no cierra también la pantalla de atrás.
    content(entry.arguments?.getLong(ID) ?: 0L) { navController.popBackStack(route + WITH_ID, inclusive = true) }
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
