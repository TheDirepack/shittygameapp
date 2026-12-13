package com.thedirepack.shittygameapp.ui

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
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.thedirepack.shittygameapp.R
import com.thedirepack.shittygameapp.core.GridPosition
import com.thedirepack.shittygameapp.core.Outcome
import com.thedirepack.shittygameapp.game.MergeDropViewModel
import com.thedirepack.shittygameapp.mechanics.drop.DropDirection
import kotlin.math.abs

@Composable
fun MergeDropScreen(
    viewModel: MergeDropViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsState()
    val state = uiState.state
    val tileByPos = state.board.items.associateBy { it.cells.first() }

    var dragDx by remember { mutableFloatStateOf(0f) }
    var dragDy by remember { mutableFloatStateOf(0f) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            ModeTopBar(
                title = stringResource(R.string.mode_merge_drop_title),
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
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.merge_score, state.score),
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = stringResource(R.string.merge_best_tile, uiState.maxTile),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 320.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .pointerInput(uiState.levelIndex) {
                            detectDragGestures(
                                onDragStart = {
                                    dragDx = 0f
                                    dragDy = 0f
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    dragDx += dragAmount.x
                                    dragDy += dragAmount.y
                                },
                                onDragEnd = {
                                    if (maxOf(abs(dragDx), abs(dragDy)) > 32f) {
                                        val dir = if (abs(dragDx) >= abs(dragDy)) {
                                            if (dragDx > 0f) DropDirection.RIGHT else DropDirection.LEFT
                                        } else {
                                            if (dragDy > 0f) DropDirection.DOWN else DropDirection.UP
                                        }
                                        viewModel.slide(dir)
                                    }
                                },
                            )
                        }
                        .padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    for (row in 0 until state.board.height) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            for (col in 0 until state.board.width) {
                                val tile = tileByPos[GridPosition(row, col)]
                                val value = tile?.value
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(1f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(tileColor(value)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (value != null) {
                                        Text(
                                            text = value.toString(),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = if (value <= 4) Color(0xFF1C1B1F) else Color.White,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Text(
                text = stringResource(R.string.merge_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                OutlinedButton(
                    onClick = { viewModel.slide(DropDirection.UP) },
                    enabled = state.outcome == Outcome.RUNNING,
                ) {
                    Text(stringResource(R.string.dir_up))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { viewModel.slide(DropDirection.LEFT) },
                        enabled = state.outcome == Outcome.RUNNING,
                    ) {
                        Text(stringResource(R.string.dir_left))
                    }
                    OutlinedButton(
                        onClick = { viewModel.slide(DropDirection.DOWN) },
                        enabled = state.outcome == Outcome.RUNNING,
                    ) {
                        Text(stringResource(R.string.dir_down))
                    }
                    OutlinedButton(
                        onClick = { viewModel.slide(DropDirection.RIGHT) },
                        enabled = state.outcome == Outcome.RUNNING,
                    ) {
                        Text(stringResource(R.string.dir_right))
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = viewModel::undo,
                    enabled = state.undo != null && state.outcome == Outcome.RUNNING,
                ) {
                    Text(stringResource(R.string.undo))
                }
                OutlinedButton(onClick = viewModel::nextBoard) {
                    Text(stringResource(R.string.next_level))
                }
            }

            OutcomeBanner(
                outcome = state.outcome,
                onNextLevel = viewModel::nextBoard,
                onRestart = viewModel::restartLevel,
                showNextOnWin = false,
            )
        }
    }
}

private fun tileColor(value: Int?): Color = when (value) {
    null -> Color(0xFFDDE4E6)
    2 -> Color(0xFFEEE4DA)
    4 -> Color(0xFFEDE0C8)
    8 -> Color(0xFFF2B179)
    16 -> Color(0xFFF59563)
    32 -> Color(0xFFF67C5F)
    64 -> Color(0xFFF65E3B)
    128 -> Color(0xFFEDCF72)
    256 -> Color(0xFFEDCC61)
    512 -> Color(0xFFEDC850)
    1024 -> Color(0xFFEDC53F)
    else -> Color(0xFF3C3A32)
}
