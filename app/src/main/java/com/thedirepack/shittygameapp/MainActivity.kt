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
import com.thedirepack.shittygameapp.game.AppHubViewModel
import com.thedirepack.shittygameapp.game.CollectRunViewModel
import com.thedirepack.shittygameapp.game.CrowdLaneViewModel
import com.thedirepack.shittygameapp.game.GameViewModel
import com.thedirepack.shittygameapp.game.MergeDropViewModel
import com.thedirepack.shittygameapp.game.PlayableMode
import com.thedirepack.shittygameapp.game.RopeReleaseViewModel
import com.thedirepack.shittygameapp.game.SandBlocksViewModel
import com.thedirepack.shittygameapp.game.SandtrixViewModel
import com.thedirepack.shittygameapp.game.StackSortViewModel
import com.thedirepack.shittygameapp.game.TowerWarViewModel
import com.thedirepack.shittygameapp.ui.AntArtScreen
import com.thedirepack.shittygameapp.ui.CollectRunScreen
import com.thedirepack.shittygameapp.ui.CrowdLaneScreen
import com.thedirepack.shittygameapp.ui.MergeDropScreen
import com.thedirepack.shittygameapp.ui.ModeSelectorScreen
import com.thedirepack.shittygameapp.ui.RopeReleaseScreen
import com.thedirepack.shittygameapp.ui.SandBlocksScreen
import com.thedirepack.shittygameapp.ui.SandtrixScreen
import com.thedirepack.shittygameapp.ui.StackSortScreen
import com.thedirepack.shittygameapp.ui.TowerWarScreen
import com.thedirepack.shittygameapp.ui.theme.ShittyGameAppTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val hubViewModel: AppHubViewModel by viewModels()
    private val antArtViewModel: GameViewModel by viewModels()
    private val ropeReleaseViewModel: RopeReleaseViewModel by viewModels()
    private val collectRunViewModel: CollectRunViewModel by viewModels()
    private val crowdLaneViewModel: CrowdLaneViewModel by viewModels()
    private val stackSortViewModel: StackSortViewModel by viewModels()
    private val sandBlocksViewModel: SandBlocksViewModel by viewModels()
    private val sandtrixViewModel: SandtrixViewModel by viewModels()
    private val towerWarViewModel: TowerWarViewModel by viewModels()
    private val mergeDropViewModel: MergeDropViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                try {
                    hubViewModel.activeMode.collect { activeMode ->
                        updateForegroundStates(foreground = true, activeMode = activeMode)
                    }
                } finally {
                    updateForegroundStates(foreground = false, activeMode = null)
                }
            }
        }
        setContent {
            ShittyGameAppTheme {
                val activeMode by hubViewModel.activeMode.collectAsState()

                BackHandler(enabled = activeMode != null) {
                    hubViewModel.returnToMenu()
                }

                when (activeMode) {
                    null -> ModeSelectorScreen(onSelectMode = hubViewModel::openMode)
                    PlayableMode.ANT_ART -> AntArtScreen(
                        viewModel = antArtViewModel,
                        onBack = hubViewModel::returnToMenu,
                    )
                    PlayableMode.ROPE_RELEASE -> RopeReleaseScreen(
                        viewModel = ropeReleaseViewModel,
                        onBack = hubViewModel::returnToMenu,
                    )
                    PlayableMode.COLLECT_RUN -> CollectRunScreen(
                        viewModel = collectRunViewModel,
                        onBack = hubViewModel::returnToMenu,
                    )
                    PlayableMode.CROWD_LANES -> CrowdLaneScreen(
                        viewModel = crowdLaneViewModel,
                        onBack = hubViewModel::returnToMenu,
                    )
                    PlayableMode.STACK_SORT -> StackSortScreen(
                        viewModel = stackSortViewModel,
                        onBack = hubViewModel::returnToMenu,
                    )
                    PlayableMode.SAND_BLOCKS -> SandBlocksScreen(
                        viewModel = sandBlocksViewModel,
                        onBack = hubViewModel::returnToMenu,
                    )
                    PlayableMode.SANDTRIX -> SandtrixScreen(
                        viewModel = sandtrixViewModel,
                        onBack = hubViewModel::returnToMenu,
                    )
                    PlayableMode.TOWER_WAR -> TowerWarScreen(
                        viewModel = towerWarViewModel,
                        onBack = hubViewModel::returnToMenu,
                    )
                    PlayableMode.MERGE_DROP -> MergeDropScreen(
                        viewModel = mergeDropViewModel,
                        onBack = hubViewModel::returnToMenu,
                    )
                }
            }
        }
    }

    private fun updateForegroundStates(foreground: Boolean, activeMode: PlayableMode?) {
        antArtViewModel.setInBackground(!foreground || activeMode != PlayableMode.ANT_ART)
        ropeReleaseViewModel.setInBackground(!foreground || activeMode != PlayableMode.ROPE_RELEASE)
        collectRunViewModel.setInBackground(!foreground || activeMode != PlayableMode.COLLECT_RUN)
        crowdLaneViewModel.setInBackground(!foreground || activeMode != PlayableMode.CROWD_LANES)
        sandBlocksViewModel.setInBackground(!foreground || activeMode != PlayableMode.SAND_BLOCKS)
        sandtrixViewModel.setInBackground(!foreground || activeMode != PlayableMode.SANDTRIX)
        towerWarViewModel.setInBackground(!foreground || activeMode != PlayableMode.TOWER_WAR)
    }
}
