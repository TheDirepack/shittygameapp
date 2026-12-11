package com.thedirepack.shittygameapp

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.thedirepack.shittygameapp.game.GameViewModel
import com.thedirepack.shittygameapp.ui.AntArtScreen
import com.thedirepack.shittygameapp.ui.theme.ShittyGameAppTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val viewModel: GameViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.setInBackground(false)
                try {
                    kotlinx.coroutines.awaitCancellation()
                } finally {
                    viewModel.setInBackground(true)
                }
            }
        }
        setContent {
            ShittyGameAppTheme {
                AntArtScreen(viewModel = viewModel)
            }
        }
    }
}
