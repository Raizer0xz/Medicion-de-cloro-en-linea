package com.example.medicindecloroenlnea

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.medicindecloroenlnea.navigation.AppNavigation
import com.example.medicindecloroenlnea.ui.theme.LocalThemeMode
import com.example.medicindecloroenlnea.ui.theme.MediciónDeCloroEnLíneaTheme
import com.example.medicindecloroenlnea.ui.theme.ThemeModeState
import com.example.medicindecloroenlnea.ui.viewmodels.MainViewModel
import com.example.medicindecloroenlnea.ui.viewmodels.UsuarioViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val preferences = getSharedPreferences("display_preferences", MODE_PRIVATE)
            var darkMode by rememberSaveable { mutableStateOf(preferences.getBoolean("dark_mode", true)) }
            MediciónDeCloroEnLíneaTheme(darkTheme = darkMode) {
                CompositionLocalProvider(
                    LocalThemeMode provides ThemeModeState(darkMode) { enabled ->
                        darkMode = enabled
                        preferences.edit().putBoolean("dark_mode", enabled).apply()
                    }
                ) {
                    val usuarioViewModel: UsuarioViewModel = viewModel()
                    val mainViewModel: MainViewModel = viewModel()
                    AppNavigation(
                        usuarioViewModel = usuarioViewModel,
                        mainViewModel = mainViewModel
                    )
                }
            }
        }
    }
}
