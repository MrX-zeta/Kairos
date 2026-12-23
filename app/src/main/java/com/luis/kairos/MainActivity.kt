package com.luis.kairos

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.luis.kairos.core.data.Settings
import com.luis.kairos.core.data.SettingsRepository
import com.luis.kairos.core.designsystem.KairosTheme
import com.luis.kairos.core.timer.TimerEngine
import com.luis.kairos.navigation.KairosNavHost
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn

class MainActivity : ComponentActivity() {
    private val container get() = (application as KairosApp).container
    private val viewModel by viewModels<MainViewModel> {
        viewModelFactory { initializer { MainViewModel(container.timer, container.settings) } }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        splash.setKeepOnScreenCondition { viewModel.settings.value == null }
        // La app es solo oscura: los íconos del sistema van claros aunque el teléfono esté en modo claro.
        enableEdgeToEdge(SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT))
        setContent {
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            settings?.let { KairosTheme(it.theme) { KairosNavHost(container, it) } }
        }
    }
}

/** Lo que la app necesita antes de su primer cuadro. */
class MainViewModel(timer: TimerEngine, repository: SettingsRepository) : ViewModel() {
    /** Nulo hasta leer los ajustes con el cronómetro ya al día: ni otro tema ni un 25:00 falso. */
    val settings: StateFlow<Settings?> = flow {
        timer.sync()
        emitAll(repository.settings)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)
}
