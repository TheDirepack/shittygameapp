package com.thedirepack.shittygameapp.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.thedirepack.shittygameapp.R
import com.thedirepack.shittygameapp.core.Outcome
import com.thedirepack.shittygameapp.game.SandBlocksViewModel
import com.thedirepack.shittygameapp.modes.sandblocks.SandBlocksPieces
import com.thedirepack.shittygameapp.modes.sandblocks.SandBlocksState

@Composable
fun SandBlocksScreen(
    viewModel: SandBlocksViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsState()
    val state = uiState.state

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color(0xFF141824),
        topBar = {
            ModeTopBar(
                title = stringResource(R.string.mode_sand_blocks_title),
                levelIndex = uiState.runIndex,
                onBack = onBack,
                onRestart = viewModel::restartLevel,
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Compact HUD: Score, Cleared bands, and Next piece preview.
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = stringResource(R.string.sand_score, state.score),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                    )
                    Text(
                        text = stringResource(R.string.sand_clears, state.linesCleared),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFB0BEC5),
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.White.copy(alpha = 0.08f))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = stringResource(R.string.sand_next),
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFFB0BEC5),
                    )
                    NextPiecePreview(
                        shapeIndex = state.nextShapeIndex,
                        colorId = state.nextColor.value,
                    )
                }
            }

            // Full-bleed fine-grained sand canvas.
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                SandPitCanvas(
                    state = state,
                    onMoveLeft = viewModel::moveLeft,
                    onMoveRight = viewModel::moveRight,
                    onRotate = viewModel::rotate,
                    onHardDrop = viewModel::hardDrop,
                    modifier = Modifier
                        .aspectRatio(state.width.toFloat() / state.height.toFloat())
                        .fillMaxSize()
                        .clip(RoundedCornerShape(14.dp)),
                )
            }

            // Ergonomic one-hand control bar (in addition to direct drag/tap on canvas).
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilledTonalButton(
                    onClick = viewModel::moveLeft,
                    enabled = state.outcome == Outcome.RUNNING,
                    modifier = Modifier.weight(1f),
                ) { Text("◀") }
                FilledTonalButton(
                    onClick = viewModel::rotate,
                    enabled = state.outcome == Outcome.RUNNING,
                    modifier = Modifier.weight(1f),
                ) { Text("↻") }
                Button(
                    onClick = viewModel::hardDrop,
                    enabled = state.outcome == Outcome.RUNNING,
                    modifier = Modifier.weight(1f),
                ) { Text("▼") }
                FilledTonalButton(
                    onClick = viewModel::moveRight,
                    enabled = state.outcome == Outcome.RUNNING,
                    modifier = Modifier.weight(1f),
                ) { Text("▶") }
            }

            OutcomeBanner(
                outcome = state.outcome,
                onNextLevel = viewModel::restartLevel,
                onRestart = viewModel::restartLevel,
            )
        }
    }
}

@Composable
private fun SandPitCanvas(
    state: SandBlocksState,
    onMoveLeft: () -> Unit,
    onMoveRight: () -> Unit,
    onRotate: () -> Unit,
    onHardDrop: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var dragAccumX by remember { mutableFloatStateOf(0f) }
    var dragAccumY by remember { mutableFloatStateOf(0f) }

    Canvas(
        modifier = modifier
            .pointerInput(state.outcome) {
                if (state.outcome != Outcome.RUNNING) return@pointerInput
                detectTapGestures { onRotate() }
            }
            .pointerInput(state.outcome) {
                if (state.outcome != Outcome.RUNNING) return@pointerInput
                detectDragGestures(
                    onDragStart = {
                        dragAccumX = 0f
                        dragAccumY = 0f
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        dragAccumX += dragAmount.x
                        dragAccumY += dragAmount.y
                        val stepPx = (size.width / (state.width / state.grainScale.toFloat())).coerceAtLeast(24f)
                        while (dragAccumX >= stepPx) {
                            onMoveRight()
                            dragAccumX -= stepPx
                        }
                        while (dragAccumX <= -stepPx) {
                            onMoveLeft()
                            dragAccumX += stepPx
                        }
                        if (dragAccumY >= stepPx * 2.2f) {
                            onHardDrop()
                            dragAccumY = 0f
                        }
                    },
                )
            },
    ) {
        val w = size.width
        val h = size.height
        val cellW = w / state.width.toFloat()
        val cellH = h / state.height.toFloat()

        // Dark pit background + subtle wall guides.
        drawRect(Color(0xFF0E1320))
        drawRect(
            color = Color(0xFF3949AB).copy(alpha = 0.55f),
            style = Stroke(width = 4f),
        )

        // Settled sand grains with subtle grain-sparkle variation.
        val pixels = state.grid.pixels
        val flashOn = state.flashingIndices.isNotEmpty() && (state.flashTicksRemaining % 2 == 1)
        for (row in 0 until state.height) {
            val rowOffset = row * state.width
            for (col in 0 until state.width) {
                val colorId = pixels[rowOffset + col] ?: continue
                val idx = rowOffset + col
                val isFlashing = flashOn && idx in state.flashingIndices
                val base = if (isFlashing) {
                    Color.White
                } else if (((row * 31 + col * 17) and 3) == 0) {
                    ArtPalette.highlightForIndex(colorId.value)
                } else {
                    ArtPalette.colorFor(colorId)
                }
                drawRect(
                    color = base,
                    topLeft = Offset(col * cellW, row * cellH),
                    size = Size(cellW + 0.6f, cellH + 0.6f),
                )
            }
        }

        // Active falling polyomino rendered as crisp sand blocks.
        val active = state.activePiece
        if (active != null) {
            val pieceColor = ArtPalette.colorFor(active.color)
            val pieceHi = ArtPalette.highlightForIndex(active.color.value)
            for (cell in active.occupiedGrainCells(state.grainScale)) {
                val shade = if (((cell.row + cell.column) and 1) == 0) pieceColor else pieceHi
                drawRect(
                    color = shade,
                    topLeft = Offset(cell.column * cellW, cell.row * cellH),
                    size = Size(cellW + 0.5f, cellH + 0.5f),
                )
            }
        }
    }
}

@Composable
private fun NextPiecePreview(shapeIndex: Int, colorId: Int) {
    Canvas(modifier = Modifier.size(34.dp)) {
        val cells = SandBlocksPieces.rotatedCells(shapeIndex, 0)
        val step = size.minDimension / 4f
        val color = ArtPalette.colorForIndex(colorId)
        for (cell in cells) {
            drawRoundRect(
                color = color,
                topLeft = Offset(cell.column * step + 1f, cell.row * step + 1f),
                size = Size(step - 2f, step - 2f),
                cornerRadius = CornerRadius(2f, 2f),
            )
        }
    }
}
