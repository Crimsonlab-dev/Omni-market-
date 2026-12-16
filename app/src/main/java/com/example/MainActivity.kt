package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.omnimarket.core.security.configureAppCheck
import com.example.omnimarket.domain.model.AppThemeMode
import com.example.omnimarket.navigation.OmniMarketAppScaffold
import com.example.omnimarket.ui.MainViewModel
import com.example.ui.theme.OmniMarketTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )

        val container = (application as OmniMarketApplication).container

        setContent {
            val mainViewModel: MainViewModel = viewModel(
                factory = MainViewModel.Factory(
                    container.marketDataRepository,
                    container.userPreferencesRepository
                )
            )
            val preferences by mainViewModel.preferences.collectAsStateWithLifecycle()

            val lifecycleOwner = LocalLifecycleOwner.current
            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    when (event) {
                        Lifecycle.Event.ON_START -> mainViewModel.startForegroundAutoRefresh()
                        Lifecycle.Event.ON_STOP -> mainViewModel.stopForegroundAutoRefresh()
                        else -> Unit
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose {
                    lifecycleOwner.lifecycle.removeObserver(observer)
                    mainViewModel.stopForegroundAutoRefresh()
                }
            }

            val useDarkTheme = when {
                !preferences.isDarkTheme -> false
                preferences.themeMode == AppThemeMode.SYSTEM -> isSystemInDarkTheme()
                else -> true
            }
            OmniMarketTheme(
                darkTheme = useDarkTheme,
                themeMode = preferences.themeMode,
                fontScale = preferences.fontScale,
                chartColorPreset = preferences.chartColorPreset
            ) {
                OmniMarketAppScaffold(container = container)
            }
        }
    }
}
