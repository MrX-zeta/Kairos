package com.luis.kairos.navigation

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.luis.kairos.core.designsystem.KairosMotion
import com.luis.kairos.core.designsystem.KairosTheme

/** Las pantallas y la barra inferior. Cada destino conserva su estado al cambiar a otro. */
@Composable
fun KairosNavHost(modifier: Modifier = Modifier, navController: NavHostController = rememberNavController()) {
    val entry by navController.currentBackStackEntryAsState()
    Column(
        modifier
            .fillMaxSize()
            .background(KairosTheme.colors.background),
    ) {
        NavHost(
            navController,
            startDestination = TopDestination.HOME.route,
            modifier = Modifier
                .weight(1f)
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)),
            enterTransition = { fadeIn(tween(KairosMotion.SCREEN_ENTER, easing = KairosMotion.easeOut)) },
            exitTransition = { fadeOut(tween(KairosMotion.SCREEN_EXIT, easing = KairosMotion.easeOut)) },
        ) {
            TopDestination.entries.forEach { destination ->
                composable(destination.route) { EmptyScreen(stringResource(destination.label)) }
            }
        }
        KairosBottomBar(
            current = TopDestination.entries.find { it.route == entry?.destination?.route },
            onSelect = { navController.openTop(it) },
        )
    }
}

private fun NavHostController.openTop(destination: TopDestination) = navigate(destination.route) {
    popUpTo(graph.findStartDestination().id) { saveState = true }
    launchSingleTop = true
    restoreState = true
}

/** Marcador mientras cada pantalla se construye en su etapa. */
@Composable
private fun EmptyScreen(title: String) {
    Text(
        title,
        Modifier
            .fillMaxSize()
            .padding(KairosTheme.spacing.screenMargin)
            .semantics { heading() },
        color = KairosTheme.colors.onSurface,
        style = KairosTheme.type.screenTitle,
    )
}
