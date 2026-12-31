package com.example.scrabble

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.scrabble.ui.GameViewModel
import com.example.scrabble.ui.ScrabbleApp
import com.example.scrabble.ui.theme.ScrabbleTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ScrabbleTheme {
                val viewModel: GameViewModel = viewModel()
                ScrabbleApp(viewModel = viewModel)
            }
        }
    }
}
