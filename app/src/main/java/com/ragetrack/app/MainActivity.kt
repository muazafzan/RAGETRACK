package com.ragetrack.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ragetrack.app.ui.RagetrackNavigation
import com.ragetrack.app.ui.theme.RAGETRACKTheme
import com.ragetrack.app.viewmodel.MainViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            RAGETRACKTheme {
                val viewModel: MainViewModel = viewModel()
                RagetrackNavigation(viewModel = viewModel)
            }
        }
    }
}