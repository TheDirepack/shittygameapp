package com.thedirepack.shittygameapp.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.collectAsState
import com.thedirepack.shittygameapp.R
import com.thedirepack.shittygameapp.core.Outcome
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
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            HeaderRow(state = state, onSelectStrategy = viewModel::selectStrategy)
            state.target?.let { TargetGrid(it) }
            SectionLabel(stringResource(R.string.section_queue_count, state.queuedSources.size))
            SourceQueuePanel(
                sources = state.queuedSources,
                onDispatchFront = viewModel::dispatchFrontSource,
            )
            Text(
                text = stringResource(
                    if (state.activeJobs.size >= state.maxActiveSlots) R.string.slots_full_hint else R.string.queue_hint,
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            SectionLabel(stringResource(R.string.section_slots_count, state.activeJobs.size, state.maxActiveSlots))
            ActiveSlotsPanel(activeJobs = state.activeJobs, maxActiveSlots = state.maxActiveSlots)
            ControlsRow(
                state = state,
                onToggleAuto = viewModel::toggleAutoStep,
                onStep = viewModel::step,
                onRestart = viewModel::restartLevel,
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
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.level_title, state.levelIndex + 1),
                style = MaterialTheme.typography.headlineSmall,
            )
            Text(
                text = stringResource(R.string.pixels_remaining, state.remainingPixels),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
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
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun ControlsRow(
    state: GameUiState,
    onToggleAuto: () -> Unit,
    onStep: () -> Unit,
    onRestart: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedButton(onClick = onToggleAuto) {
            Text(
                if (state.autoStep) {
                    stringResource(R.string.auto_on)
                } else {
                    stringResource(R.string.auto_off)
                },
            )
        }
        Button(onClick = onStep, enabled = state.outcome == Outcome.RUNNING) {
            Text(stringResource(R.string.step_now))
        }
        TextButton(onClick = onRestart) {
            Text(stringResource(R.string.restart))
        }
    }
}
