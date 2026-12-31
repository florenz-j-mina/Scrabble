package com.example.scrabble

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.scrabble.ui.GameViewModel
import com.example.scrabble.ui.ScrabbleApp
import com.example.scrabble.ui.theme.ScrabbleTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: GameViewModel = viewModel()
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            ScrabbleTheme(dynamicColor = state.settings.dynamicColor) {
                ScrabbleApp(viewModel = viewModel)
            }
        }
    }
}
