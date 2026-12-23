package com.luis.kairos.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.luis.kairos.AppContainer
import com.luis.kairos.R
import com.luis.kairos.core.data.Settings
import com.luis.kairos.core.designsystem.KairosMotion
import com.luis.kairos.core.designsystem.KairosTheme
import com.luis.kairos.feature.home.HomeScreen
import com.luis.kairos.feature.home.HomeViewModel
import kotlinx.coroutines.flow.flowOf

private const val SETTINGS = "settings"
private const val NEW_SUBJECT = "subjects/new"

/** Las pantallas y la barra inferior. Cada destino conserva su estado al cambiar a otro. */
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
    Scaffold(
        modifier,
        bottomBar = {
            AnimatedVisibility(top != null, enter = enter, exit = exit) {
                KairosBottomBar(top, onSelect = { navController.openTop(it) })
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
                            // Al unir con Lógica: container.subjects.overviews()
                            overviews = flowOf(emptyList()),
                        )
                    },
                    onSettings = { navController.open(SETTINGS) },
                    onAddSubject = { navController.open(NEW_SUBJECT) },
                    Modifier.padding(barPadding),
                )
            }
            listOf(TopDestination.SESSIONS, TopDestination.STATS).forEach { destination ->
                composable(destination.route) {
                    EmptyScreen(stringResource(destination.label), Modifier.padding(barPadding))
                }
            }
            composable(SETTINGS) {
                EmptyScreen(stringResource(R.string.home_settings), Modifier.safeDrawingPadding())
            }
            composable(NEW_SUBJECT) {
                EmptyScreen(stringResource(R.string.subject_new_title), Modifier.safeDrawingPadding())
            }
        }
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
private fun EmptyScreen(title: String, modifier: Modifier) {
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
