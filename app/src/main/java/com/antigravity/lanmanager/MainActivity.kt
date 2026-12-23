package com.antigravity.lanmanager

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.antigravity.lanmanager.ui.LanViewModel
import com.antigravity.lanmanager.ui.screens.MainScreen
import com.antigravity.lanmanager.ui.theme.LanManagerTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            LanManagerTheme {
                val vm: LanViewModel = viewModel()
                val uiState by vm.uiState.collectAsStateWithLifecycle()
                MainScreen(uiState = uiState, viewModel = vm)
            }
        }
    }
}
