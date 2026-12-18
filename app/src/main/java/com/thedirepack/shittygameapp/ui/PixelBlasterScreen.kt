package com.thedirepack.shittygameapp.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.thedirepack.shittygameapp.R
import com.thedirepack.shittygameapp.core.Outcome
import com.thedirepack.shittygameapp.game.PixelBlasterViewModel
import com.thedirepack.shittygameapp.modes.pixelblaster.Blaster

@Composable
fun PixelBlasterScreen(
    viewModel: PixelBlasterViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsState()
    val state = uiState.state
    val running = uiState.outcome == Outcome.RUNNING

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color(0xFF141B29),
        topBar = {
            ModeTopBar(
                title = stringResource(R.string.mode_pixel_blaster_title),
                levelIndex = uiState.levelIndex,
                difficultyTier = uiState.difficultyTier,
                onBack = onBack,
                onRestart = viewModel::restartLevel,
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.pixel_blaster_pixels, uiState.pixelsLeft),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                )
                Text(
                    text = stringResource(R.string.pixel_blaster_queue, uiState.queuedCount),
                    style = MaterialTheme.typography.labelLarge,
                    color = Color(0xFF80CBC4),
                )
            }

            TargetGrid(
                grid = state.target,
                modifier = Modifier.fillMaxWidth(),
            )

            Text(
                text = stringResource(R.string.pixel_blaster_belt),
                style = MaterialTheme.typography.labelLarge,
                color = Color(0xFF80CBC4),
                modifier = Modifier.fillMaxWidth(),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF1E293D))
                    .padding(6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                for (blaster in state.belt) {
                    BeltSlot(blaster = blaster, modifier = Modifier.weight(1f))
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (state.queuedBlasters.isEmpty()) {
                    Text(
                        text = "Queue empty",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF78909C),
                    )
                }
                state.queuedBlasters.forEach { blaster ->
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(ArtPalette.colorFor(blaster.color)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "${blaster.ammo}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                        )
                    }
                }
            }

            OutcomeBanner(
                outcome = uiState.outcome,
                onNextLevel = viewModel::nextLevel,
                onRestart = viewModel::restartLevel,
                lostText = stringResource(R.string.pixel_blaster_stuck),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    onClick = viewModel::dispatchFirst,
                    enabled = running && uiState.queuedCount > 0 && uiState.beltOccupancy < state.belt.size,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(stringResource(R.string.pixel_blaster_dispatch))
                }
                OutlinedButton(
                    onClick = viewModel::stepOnce,
                    enabled = running,
                ) {
                    Text(stringResource(R.string.pixel_blaster_step), color = Color.White)
                }
                OutlinedButton(
                    onClick = viewModel::toggleAutoRun,
                    enabled = running,
                ) {
                    Text(
                        text = if (uiState.autoRun) stringResource(R.string.pixel_blaster_auto) else "Auto: off",
                        color = Color.White,
                    )
                }
            }

            Text(
                text = stringResource(R.string.pixel_blaster_hint),
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFFB0BEC5),
            )
        }
    }
}

/** One belt slot: the blaster's color as the tile fill, its remaining ammo as the badge. */
@Composable
private fun BeltSlot(
    blaster: Blaster?,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.aspectRatio(1f),
        shape = RoundedCornerShape(8.dp),
        color = if (blaster != null) ArtPalette.colorFor(blaster.color) else Color(0xFF273449),
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (blaster != null) {
                Text(
                    text = "${blaster.ammo}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                )
            }
        }
    }
}