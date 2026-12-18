package com.thedirepack.shittygameapp.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.Brush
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
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = stringResource(R.string.merge_score, state.score),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "Best: ${uiState.bestScore}  •  Moves: ${uiState.moves}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    text = stringResource(R.string.merge_best_tile, uiState.maxTile),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 360.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFFBBADA0))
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
                                    if (maxOf(abs(dragDx), abs(dragDy)) > 28f) {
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
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    for (row in 0 until state.board.height) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            for (col in 0 until state.board.width) {
                                val position = GridPosition(row, col)
                                val tile = tileByPos[position]
                                val value = tile?.value
                                val isObstacle = position in state.board.obstacles
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(1f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(
                                            if (isObstacle) {
                                                Brush.verticalGradient(
                                                    listOf(Color(0xFF6E7681), Color(0xFF495057))
                                                )
                                            } else {
                                                Brush.verticalGradient(
                                                    listOf(tileColor(value), tileColor(value))
                                                )
                                            },
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (isObstacle) {
                                        // Steel rim so blocked cells read as immovable walls.
                                        Box(
                                            modifier = Modifier
                                                .matchParentSize()
                                                .border(
                                                    width = 2.dp,
                                                    color = Color(0xFF343A40),
                                                    shape = RoundedCornerShape(8.dp),
                                                ),
                                        )
                                    }
                                    if (value != null) {
                                        Text(
                                            text = value.toString(),
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = if (value <= 4) Color(0xFF776E65) else Color.White,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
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
    null -> Color(0xFFCDC1B4)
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
