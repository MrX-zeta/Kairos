package com.luis.kairos

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.drawable.toDrawable
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.luis.kairos.core.data.AppMode
import com.luis.kairos.core.data.Settings
import com.luis.kairos.core.data.SettingsRepository
import com.luis.kairos.core.data.withSavedLanguage
import com.luis.kairos.core.designsystem.KairosMotion
import com.luis.kairos.core.designsystem.KairosTheme
import com.luis.kairos.core.designsystem.colorScheme
import com.luis.kairos.core.timer.TimerEngine
import com.luis.kairos.feature.onboarding.OnboardingScreen
import com.luis.kairos.navigation.KairosNavHost
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val container get() = (application as KairosApp).container
    private val viewModel by viewModels<MainViewModel> {
        viewModelFactory { initializer { MainViewModel(container.timer, container.settings) } }
    }

    /** El aviso que se tocó, hasta que la navegación lo atiende. */
    private var opened by mutableStateOf<Intent?>(null)

    // Desde Android 13, la pantalla ya llega con el idioma de la app.
    override fun attachBaseContext(newBase: Context) =
        super.attachBaseContext(if (Build.VERSION.SDK_INT >= 33) newBase else newBase.withSavedLanguage())

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        // Hasta que el modo elegido ya pintó la ventana: soltarlo antes dejaría ver un cuadro del otro.
        var painted = false
        splash.setKeepOnScreenCondition { !painted }
        enableEdgeToEdge()
        // Al girar el teléfono o volver desde Recientes, el mismo aviso ya se atendió.
        val fromRecents = intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
        if (savedInstanceState == null && !fromRecents) opened = intent
        setContent {
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            settings?.let { current ->
                // Se lee aunque el modo esté fijo: al cambiar el teléfono, Android repinta las barras y hay que corregirlas.
                val phoneDark = isSystemInDarkTheme()
                val light = if (current.mode == AppMode.SYSTEM) !phoneDark else current.mode == AppMode.LIGHT
                SideEffect {
                    paintWindow(current.theme.colorScheme(light).background, light)
                    painted = true
                }
                KairosTheme(current.theme, light) {
                    AnimatedContent(
                        current.onboardingSeen,
                        transitionSpec = { KairosMotion.screenEnter togetherWith KairosMotion.screenExit },
                    ) { seen ->
                        if (seen) {
                            KairosNavHost(container, current, opened, onOpened = { opened = null })
                        } else {
                            OnboardingScreen(viewModel::finishOnboarding)
                        }
                    }
                }
            }
        }
    }

    /** Lo que dibuja Android sigue al modo de la app, no al del teléfono. */
    private fun paintWindow(background: ComposeColor, light: Boolean) {
        window.setBackgroundDrawable(background.toArgb().toDrawable())
        val bars = if (light) SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT) else SystemBarStyle.dark(Color.TRANSPARENT)
        enableEdgeToEdge(bars, bars)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        opened = intent
    }
}

/** Lo que la app necesita antes de su primer cuadro. */
class MainViewModel(timer: TimerEngine, private val repository: SettingsRepository) : ViewModel() {
    /** Nulo hasta leer los ajustes con el cronómetro ya al día: ni otro tema ni un 25:00 falso. */
    val settings: StateFlow<Settings?> = flow {
        timer.sync()
        emitAll(repository.settings)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun finishOnboarding() {
        viewModelScope.launch { repository.update { it.copy(onboardingSeen = true) } }
    }
}
