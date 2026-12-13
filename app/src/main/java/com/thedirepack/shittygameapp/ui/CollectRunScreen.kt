package com.thedirepack.shittygameapp.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.thedirepack.shittygameapp.R
import com.thedirepack.shittygameapp.game.CollectRunViewModel
import com.thedirepack.shittygameapp.modes.collectrun.CollectRunDirection
import com.thedirepack.shittygameapp.modes.collectrun.CollectRunObjective

@Composable
fun CollectRunScreen(
    viewModel: CollectRunViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsState()
    val state = uiState.state
    val objective = state.objective

    var dragOrigin by remember { mutableStateOf<Offset?>(null) }
    var dragCurrent by remember { mutableStateOf<Offset?>(null) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            ModeTopBar(
                title = stringResource(R.string.mode_collect_run_title),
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
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                uiState.strategies.forEach { strategy ->
                    FilterChip(
                        selected = strategy.id == uiState.generatorId,
                        onClick = { viewModel.selectStrategy(strategy.id) },
                        label = { Text(strategy.label) },
                        modifier = Modifier.semantics { contentDescription = "Collector mode ${strategy.label}" },
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                when (objective) {
                    CollectRunObjective.CollectAll -> {
                        Text(
                            text = stringResource(R.string.collect_picked, uiState.collectedCount, uiState.totalPickups),
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                    is CollectRunObjective.TimedScore -> {
                        Text(
                            text = stringResource(R.string.collect_score_target, state.score, objective.target),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        val remainingTicks = (objective.timeLimitTicks - state.tick).coerceAtLeast(0L)
                        Text(
                            text = stringResource(R.string.collect_time_left, remainingTicks),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                Text(
                    text = stringResource(R.string.collect_size, uiState.growthLevel),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (objective is CollectRunObjective.TimedScore) {
                LinearProgressIndicator(
                    progress = { (state.score.toFloat() / objective.target.toFloat()).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth(),
                )
            } else if (uiState.totalPickups > 0) {
                LinearProgressIndicator(
                    progress = { (uiState.collectedCount.toFloat() / uiState.totalPickups.toFloat()).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(
                    modifier = Modifier
                        .widthIn(max = 310.dp)
                        .fillMaxWidth()
                        .aspectRatio(state.width.toFloat() / state.height.toFloat())
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .pointerInput(uiState.levelIndex, uiState.generatorId) {
                            detectDragGestures(
                                onDragStart = { offset ->
                                    dragOrigin = offset
                                    dragCurrent = offset
                                },
                                onDrag = { change, _ ->
                                    change.consume()
                                    val origin = dragOrigin ?: change.position
                                    dragCurrent = change.position
                                    viewModel.setVectorIntent(
                                        (change.position.x - origin.x).toDouble(),
                                        (change.position.y - origin.y).toDouble(),
                                    )
                                },
                                onDragEnd = {
                                    dragOrigin = null
                                    dragCurrent = null
                                    viewModel.setVectorIntent(0.0, 0.0)
                                },
                                onDragCancel = {
                                    dragOrigin = null
                                    dragCurrent = null
                                    viewModel.setVectorIntent(0.0, 0.0)
                                },
                            )
                        },
                ) {
                    val cellW = size.width / state.width.toFloat()
                    val cellH = size.height / state.height.toFloat()

                    for (r in 1 until state.height) {
                        val y = r * cellH
                        drawLine(Color.Gray.copy(alpha = 0.2f), Offset(0f, y), Offset(size.width, y), 1f)
                    }
                    for (c in 1 until state.width) {
                        val x = c * cellW
                        drawLine(Color.Gray.copy(alpha = 0.2f), Offset(x, 0f), Offset(x, size.height), 1f)
                    }

                    state.walls.forEach { wall ->
                        drawRect(
                            color = Color(0xFF37474F),
                            topLeft = Offset(wall.x * cellW, wall.y * cellH),
                            size = Size(cellW, cellH),
                        )
                    }

                    state.pickups.forEach { pickup ->
                        if (pickup.collected) return@forEach
                        val color = when {
                            pickup.points >= 5 -> Color(0xFFFFD54F)
                            pickup.points >= 2 -> Color(0xFF64B5F6)
                            else -> Color(0xFF4DB6AC)
                        }
                        val radius = (state.pickupRadius.toFloat() * cellW) * when {
                            pickup.points >= 5 -> 1.15f
                            pickup.points >= 2 -> 1.0f
                            else -> 0.85f
                        }
                        drawCircle(
                            color = color,
                            radius = radius,
                            center = Offset(pickup.x.toFloat() * cellW, pickup.y.toFloat() * cellH),
                        )
                    }

                    val playerCenter = Offset(state.player.x.toFloat() * cellW, state.player.y.toFloat() * cellH)
                    drawCircle(
                        color = Color(0xFF006874).copy(alpha = 0.20f),
                        radius = uiState.absorbRadius.toFloat() * cellW,
                        center = playerCenter,
                    )
                    drawCircle(
                        color = Color(0xFF006874).copy(alpha = 0.5f),
                        radius = uiState.absorbRadius.toFloat() * cellW,
                        center = playerCenter,
                        style = Stroke(width = 2f),
                    )
                    drawCircle(
                        color = Color(0xFFE57373),
                        radius = uiState.bodyRadius.toFloat() * cellW,
                        center = playerCenter,
                    )

                    val origin = dragOrigin
                    val current = dragCurrent
                    if (origin != null && current != null) {
                        drawCircle(color = Color.White.copy(alpha = 0.35f), radius = 28f, center = origin, style = Stroke(2f))
                        drawLine(color = Color.White.copy(alpha = 0.8f), start = origin, end = current, strokeWidth = 4f)
                    }
                }
            }

            Text(
                text = stringResource(R.string.collect_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                OutlinedButton(onClick = { viewModel.setDirection(CollectRunDirection.UP) }) {
                    Text(stringResource(R.string.dir_up))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { viewModel.setDirection(CollectRunDirection.LEFT) }) {
                        Text(stringResource(R.string.dir_left))
                    }
                    OutlinedButton(onClick = { viewModel.setDirection(CollectRunDirection.NONE) }) {
                        Text(stringResource(R.string.dir_stop))
                    }
                    OutlinedButton(onClick = { viewModel.setDirection(CollectRunDirection.RIGHT) }) {
                        Text(stringResource(R.string.dir_right))
                    }
                }
                OutlinedButton(onClick = { viewModel.setDirection(CollectRunDirection.DOWN) }) {
                    Text(stringResource(R.string.dir_down))
                }
            }

            OutcomeBanner(
                outcome = state.outcome,
                onNextLevel = viewModel::nextLevel,
                onRestart = viewModel::restartLevel,
                lostText = if (objective is CollectRunObjective.TimedScore) {
                    stringResource(R.string.collect_lost_time)
                } else {
                    null
                },
            )
        }
    }
}
