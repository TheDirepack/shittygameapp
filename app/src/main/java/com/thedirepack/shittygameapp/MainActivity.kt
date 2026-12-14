package com.thedirepack.shittygameapp

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.thedirepack.shittygameapp.game.AppGameRegistry
import com.thedirepack.shittygameapp.game.AppHubViewModel
import com.thedirepack.shittygameapp.ui.ModeSelectorScreen
import com.thedirepack.shittygameapp.ui.theme.ShittyGameAppTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val hubViewModel: AppHubViewModel by viewModels()
    private val isAppForeground = MutableStateFlow(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                isAppForeground.value = true
                try {
                    kotlinx.coroutines.awaitCancellation()
                } finally {
                    isAppForeground.value = false
                }
            }
        }
        setContent {
            ShittyGameAppTheme {
                val activeMode by hubViewModel.activeMode.collectAsState()
                val foreground by isAppForeground.collectAsState()

                BackHandler(enabled = activeMode != null) {
                    hubViewModel.returnToMenu()
                }

                if (activeMode == null) {
                    ModeSelectorScreen(onSelectMode = hubViewModel::openMode)
                } else {
                    val plugin = AppGameRegistry.byMode(activeMode!!)
                    plugin.Screen(
                        owner = this@MainActivity,
                        isForeground = foreground,
                        onBack = hubViewModel::returnToMenu,
                    )
                }
            }
        }
    }
}
