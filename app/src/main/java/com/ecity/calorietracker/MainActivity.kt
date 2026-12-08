package com.ecity.calorietracker

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ecity.calorietracker.ui.navigation.ECityNavHost
import com.ecity.calorietracker.ui.theme.ECityTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
            val systemDark = isSystemInDarkTheme()
            val darkTheme = themeMode?.isDark(systemDark) ?: systemDark

            // Status/navigation bar icons follow the app's theme setting, not just the system's,
            // so they stay readable when the user forces light or dark.
            DisposableEffect(darkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { darkTheme },
                    navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { darkTheme },
                )
                onDispose { }
            }

            ECityTheme(darkTheme = darkTheme) {
                Surface(Modifier.fillMaxSize()) {
                    val start by viewModel.startDestination.collectAsStateWithLifecycle()
                    // DataStore answers in a few ms; show an empty surface until then.
                    if (themeMode != null) start?.let { ECityNavHost(startDestination = it) }
                }
            }
        }
    }
}
