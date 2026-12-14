package com.thedirepack.shittygameapp.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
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
    val antProgress = remember { Animatable(1f) }

    LaunchedEffect(state.removalNonce) {
        if (state.recentRemovals.isNotEmpty()) {
            antProgress.snapTo(0f)
            antProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 70, easing = LinearEasing),
            )
        }
    }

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

            // Pixel-art grid + animated worker ants carrying removed blocks back toward the slots.
            Box(modifier = Modifier.fillMaxWidth()) {
                state.target?.let { grid ->
                    TargetGrid(grid)
                    val p = antProgress.value
                    if (state.recentRemovals.isNotEmpty() && p < 1f) {
                        Canvas(modifier = Modifier.matchParentSize()) {
                            val cellW = size.width / grid.width.toFloat()
                            val cellH = size.height / grid.height.toFloat()
                            state.recentRemovals.forEachIndexed { idx, removal ->
                                val start = Offset(
                                    x = (removal.position.column + 0.5f) * cellW,
                                    y = (removal.position.row + 0.5f) * cellH,
                                )
                                val slotFraction = ((idx % state.maxActiveSlots) + 0.5f) / state.maxActiveSlots.toFloat()
                                val nest = Offset(
                                    x = size.width * slotFraction,
                                    y = size.height + 16f,
                                )
                                // Subtle trail line + returning worker ant carrying the colored pixel crumb.
                                drawLine(
                                    color = ArtPalette.colorFor(removal.color).copy(alpha = 0.25f * (1f - p)),
                                    start = start,
                                    end = nest,
                                    strokeWidth = 3f,
                                )
                                val pos = Offset(
                                    x = start.x + (nest.x - start.x) * p,
                                    y = start.y + (nest.y - start.y) * p,
                                )
                                drawCircle(Color(0xFF1A1A1A), radius = 4f, center = Offset(pos.x, pos.y - 5f))
                                drawCircle(Color(0xFF1A1A1A), radius = 5f, center = pos)
                                drawCircle(Color(0xFF1A1A1A), radius = 6f, center = Offset(pos.x, pos.y + 6f))
                                val crumb = minOf(cellW, cellH) * 0.65f
                                drawRoundRect(
                                    color = ArtPalette.colorFor(removal.color),
                                    topLeft = Offset(pos.x - crumb / 2f, pos.y - crumb / 2f - 4f),
                                    size = Size(crumb, crumb),
                                    cornerRadius = CornerRadius(3f, 3f),
                                )
                            }
                        }
                    }
                }
            }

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
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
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
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (state.artName != null) {
                Text(
                    text = state.artName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
            }
            Text(
                text = stringResource(R.string.pixels_remaining, state.remainingPixels),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
