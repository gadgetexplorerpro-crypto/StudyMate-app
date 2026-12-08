package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.StudyMateApp
import com.example.ui.theme.StudyMateTheme
import com.example.ui.viewmodel.StudyMateViewModel
import com.example.ui.viewmodel.StudyTimerViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as StudyMateApplication).container
        setContent {
            val viewModel: StudyMateViewModel = viewModel(factory = StudyMateViewModel.Factory(container))
            val timerViewModel: StudyTimerViewModel = viewModel(factory = StudyTimerViewModel.Factory(container))
            val prefs by viewModel.preferences.collectAsStateWithLifecycle()

            StudyMateTheme(
                themeMode = prefs.themeMode,
                accentTheme = prefs.accentTheme,
                fontSizePreference = prefs.fontSize
            ) {
                StudyMateApp(
                    viewModel = viewModel,
                    timerViewModel = timerViewModel
                )
            }
        }
    }
}
