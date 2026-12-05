package com.nambaveedu.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nambaveedu.app.ui.navigation.NambaNavGraph
import com.nambaveedu.app.ui.settings.AppSettingsViewModel
import com.nambaveedu.app.ui.theme.NambaVeeduTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val settingsViewModel: AppSettingsViewModel = hiltViewModel()
            val settingsState by settingsViewModel.uiState.collectAsStateWithLifecycle()
            NambaVeeduTheme(darkTheme = settingsState.isDarkTheme) {
                NambaNavGraph(settingsViewModel = settingsViewModel)
            }
        }
    }
}
