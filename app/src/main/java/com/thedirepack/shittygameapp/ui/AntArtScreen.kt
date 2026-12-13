package com.thedirepack.shittygameapp.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.thedirepack.shittygameapp.R
import com.thedirepack.shittygameapp.game.GameUiState
import com.thedirepack.shittygameapp.game.GameViewModel

@Composable
fun AntArtScreen(
    viewModel: GameViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsState()
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            ModeTopBar(
                title = stringResource(R.string.mode_ant_art_title),
                levelIndex = state.levelIndex,
                onBack = onBack,
                onRestart = viewModel::restartLevel,
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            HeaderRow(state = state, onSelectStrategy = viewModel::selectStrategy)
            state.target?.let { TargetGrid(it) }
            ActiveSlotsPanel(activeJobs = state.activeJobs, maxActiveSlots = state.maxActiveSlots)
            SourceQueuePanel(
                sources = state.queuedSources,
                onDispatchSource = viewModel::dispatchSource,
            )
            OutcomeBanner(
                outcome = state.outcome,
                onNextLevel = viewModel::nextLevel,
                onRestart = viewModel::restartLevel,
            )
        }
    }
}

@Composable
private fun HeaderRow(state: GameUiState, onSelectStrategy: (String) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            state.strategies.forEach { strategy ->
                FilterChip(
                    selected = strategy.id == state.generatorId,
                    onClick = { onSelectStrategy(strategy.id) },
                    label = { Text(strategy.label) },
                    modifier = Modifier.semantics { contentDescription = "Generator strategy ${strategy.label}" },
                )
            }
        }
        Text(
            text = stringResource(R.string.pixels_remaining, state.remainingPixels),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
