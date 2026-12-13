package com.thedirepack.shittygameapp.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.thedirepack.shittygameapp.R
import com.thedirepack.shittygameapp.core.Outcome
import com.thedirepack.shittygameapp.game.CrowdLaneViewModel
import com.thedirepack.shittygameapp.modes.gatebattle.GateOperation

@Composable
fun CrowdLaneScreen(
    viewModel: CrowdLaneViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsState()
    val state = uiState.state
    val config = state.config
    val crowd = state.crowd
    val barrierOpen = crowd.barrierProgress >= config.barrierThreshold

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            ModeTopBar(
                title = stringResource(R.string.mode_crowd_lanes_title),
                levelIndex = uiState.levelIndex,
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
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.crowd_target_hp, crowd.targetHealth, config.targetHealth),
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = stringResource(R.string.crowd_ammo, crowd.ammunition),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            LinearProgressIndicator(
                progress = { (crowd.targetHealth.toFloat() / config.targetHealth.toFloat()).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth(),
            )

            Text(
                text = if (barrierOpen) {
                    stringResource(R.string.crowd_barrier_open)
                } else {
                    stringResource(R.string.crowd_barrier_progress, crowd.barrierProgress, config.barrierThreshold)
                },
                style = MaterialTheme.typography.bodyMedium,
            )
            if (config.barrierThreshold > 0) {
                LinearProgressIndicator(
                    progress = { (crowd.barrierProgress.toFloat() / config.barrierThreshold.toFloat()).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFFE57373))
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(R.string.crowd_target_hp, crowd.targetHealth, config.targetHealth),
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                        )
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (barrierOpen) Color(0xFF81C784) else Color(0xFFFFB74D))
                            .padding(vertical = 6.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (barrierOpen) {
                                stringResource(R.string.crowd_barrier_open)
                            } else {
                                stringResource(R.string.crowd_barrier_progress, crowd.barrierProgress, config.barrierThreshold)
                            },
                            color = Color.Black,
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }

                    for (stage in (config.stages - 1) downTo 0) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            for (lane in 0 until config.lanes) {
                                val gate = config.gates.firstOrNull { it.lane == lane && it.stage == stage }
                                val groupsHere = crowd.groups.filter { it.lane == lane && it.stage == stage }
                                val isAimed = lane == crowd.lane
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(52.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(MaterialTheme.colorScheme.surface)
                                        .then(
                                            if (isAimed) {
                                                Modifier.border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(8.dp))
                                            } else {
                                                Modifier
                                            },
                                        )
                                        .padding(4.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        if (gate != null) {
                                            val (label, bg) = gateBadge(gate.operation)
                                            Text(
                                                text = label,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = bg,
                                            )
                                        }
                                        if (groupsHere.isNotEmpty()) {
                                            val total = groupsHere.sumOf { it.strength }
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(Color(0xFF64B5F6))
                                                    .padding(horizontal = 8.dp, vertical = 2.dp),
                                            ) {
                                                Text(
                                                    text = total.toString(),
                                                    color = Color.White,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Bold,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (crowd.firing) Color(0xFF006874) else Color(0xFF455A64))
                            .pointerInput(uiState.levelIndex, config.lanes) {
                                awaitEachGesture {
                                    val down = awaitFirstDown()
                                    down.consume()
                                    val lane0 = ((down.position.x / size.width) * config.lanes)
                                        .toInt()
                                        .coerceIn(0, config.lanes - 1)
                                    viewModel.aim(lane0)
                                    viewModel.setFiring(true)
                                    do {
                                        val event = awaitPointerEvent()
                                        val change = event.changes.firstOrNull()
                                        if (change != null && change.pressed) {
                                            change.consume()
                                            val nextLane = ((change.position.x / size.width) * config.lanes)
                                                .toInt()
                                                .coerceIn(0, config.lanes - 1)
                                            viewModel.aim(nextLane)
                                        }
                                    } while (event.changes.any { it.pressed })
                                    viewModel.setFiring(false)
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "${stringResource(R.string.crowd_rail_label)} (${stringResource(R.string.crowd_lane_button, crowd.lane + 1)})",
                            color = Color.White,
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }

            Text(
                text = stringResource(R.string.crowd_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                for (lane in 0 until config.lanes) {
                    OutlinedButton(
                        onClick = { viewModel.aim(lane) },
                        enabled = state.outcome == Outcome.RUNNING,
                    ) {
                        Text(stringResource(R.string.crowd_lane_button, lane + 1))
                    }
                }
                Button(
                    onClick = viewModel::toggleFiring,
                    enabled = state.outcome == Outcome.RUNNING,
                ) {
                    Text(
                        stringResource(
                            if (crowd.firing) R.string.crowd_fire_hold else R.string.crowd_fire_idle,
                        ),
                    )
                }
            }

            OutcomeBanner(
                outcome = state.outcome,
                onNextLevel = viewModel::nextLevel,
                onRestart = viewModel::restartLevel,
                lostText = stringResource(R.string.crowd_lost_ammo),
            )
        }
    }
}

private fun gateBadge(operation: GateOperation): Pair<String, Color> = when (operation) {
    is GateOperation.Multiply -> "×${operation.factor}" to Color(0xFF2E7D32)
    is GateOperation.Add -> if (operation.delta >= 0) {
        "+${operation.delta}" to Color(0xFF00695C)
    } else {
        "${operation.delta}" to Color(0xFFC62828)
    }
    is GateOperation.Divide -> "÷${operation.divisor}" to Color(0xFFC62828)
}
